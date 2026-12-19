package com.uniconnect.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.concurrent.Semaphore;

/** Reject excess work promptly so requests cannot exhaust servlet or database threads. */
public final class TrafficGuardFilter extends OncePerRequestFilter {
    private final RequestBudget budget = new RequestBudget(Clock.systemUTC(), 20000);
    private final Semaphore requests;
    private final Semaphore credentials;
    private final Semaphore uploads;
    private final int authPerMinute;
    private final int uploadsPerMinute;

    public TrafficGuardFilter(int maxRequests, int maxAuth, int maxUploads,
                              int authPerMinute, int uploadsPerMinute) {
        this.requests = new Semaphore(maxRequests);
        this.credentials = new Semaphore(maxAuth);
        this.uploads = new Semaphore(maxUploads);
        this.authPerMinute = authPerMinute;
        this.uploadsPerMinute = uploadsPerMinute;
    }

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return "OPTIONS".equals(request.getMethod()) || !path.startsWith("/api/")
                || "/api/health".equals(path);
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                               FilterChain chain) throws ServletException, IOException {
        String path = request.getServletPath();
        boolean auth = "POST".equals(request.getMethod())
                && (path.equals("/api/auth/login") || path.equals("/api/auth/register"));
        boolean upload = ("POST".equals(request.getMethod()) || "PUT".equals(request.getMethod()))
                && request.getContentType() != null
                && request.getContentType().toLowerCase(java.util.Locale.ROOT).startsWith("multipart/");
        if (auth || upload) {
            // Use the socket peer. Forwarded headers must only be interpreted by a trusted ingress.
            long retry = budget.acquire((auth ? "auth:" : "upload:") + request.getRemoteAddr(),
                    auth ? authPerMinute : uploadsPerMinute, 60000);
            if (retry > 0) {
                reject(response, 429, retry, "Too many requests. Please try again later.");
                return;
            }
        }
        if (!requests.tryAcquire()) {
            reject(response, 503, 2, "The service is busy. Please try again shortly.");
            return;
        }
        Semaphore expensive = auth ? credentials : upload ? uploads : null;
        boolean acquired = false;
        try {
            if (expensive != null) {
                acquired = expensive.tryAcquire();
                if (!acquired) {
                    reject(response, 503, 2, "The service is busy. Please try again shortly.");
                    return;
                }
            }
            chain.doFilter(request, response);
        } finally {
            if (acquired) expensive.release();
            requests.release();
        }
    }

    private void reject(HttpServletResponse response, int status, long retry, String message) throws IOException {
        response.setStatus(status);
        response.setHeader("Retry-After", Long.toString(retry));
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\"}");
    }
}
