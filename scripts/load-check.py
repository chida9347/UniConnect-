"""Read-only concurrent HTTP check. Run only against a service you operate."""
import argparse
import concurrent.futures
import os
import statistics
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", default="http://127.0.0.1:8080/api/health")
    parser.add_argument("--users", type=int, default=10)
    parser.add_argument("--requests-per-user", type=int, default=10)
    parser.add_argument("--timeout", type=float, default=10)
    parser.add_argument("--allow-remote", action="store_true")
    args = parser.parse_args()
    parsed = urllib.parse.urlparse(args.url)
    if parsed.scheme not in ("http", "https") or not parsed.hostname or parsed.username or parsed.password:
        parser.error("Use an HTTP(S) URL without embedded credentials")
    if parsed.hostname not in ("localhost", "127.0.0.1", "::1") and not args.allow_remote:
        parser.error("Remote targets require --allow-remote and authorization")
    if not 1 <= args.users <= 500 or not 1 <= args.requests_per_user <= 1000 or args.timeout <= 0:
        parser.error("Users must be 1–500, requests per user 1–1000, and timeout positive")
    token = os.environ.get("UNICONNECT_LOAD_TOKEN")
    if token and parsed.scheme != "https" and parsed.hostname not in ("localhost", "127.0.0.1", "::1"):
        parser.error("Authenticated remote checks require HTTPS")
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, req, fp, code, msg, headers, newurl):
            return None
    opener = urllib.request.build_opener(NoRedirect)
    headers = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    def worker(_):
        results = []
        for _ in range(args.requests_per_user):
            start = time.perf_counter()
            try:
                request = urllib.request.Request(args.url, headers=headers, method="GET")
                with opener.open(request, timeout=args.timeout) as response:
                    response.read()
                    status = response.status
            except urllib.error.HTTPError as error:
                status = error.code
            except (urllib.error.URLError, TimeoutError, OSError):
                status = "connection_error"
            results.append((status, (time.perf_counter() - start) * 1000))
        return results
    start = time.perf_counter()
    with concurrent.futures.ThreadPoolExecutor(max_workers=args.users) as pool:
        results = [item for batch in pool.map(worker, range(args.users)) for item in batch]
    elapsed = time.perf_counter() - start
    counts = Counter(status for status, _ in results)
    times = sorted(ms for _, ms in results)
    failures = sum(count for status, count in counts.items() if not isinstance(status, int) or status >= 400)
    print(f"Requests: {len(results)} | seconds: {elapsed:.2f} | requests/sec: {len(results)/elapsed:.1f}")
    print(f"Status counts: {dict(counts)} | failures: {failures}/{len(results)}")
    print(f"Median: {statistics.median(times):.1f} ms | p95: {times[max(0, (len(times)*95+99)//100-1)]:.1f} ms")
    raise SystemExit(1 if failures else 0)

if __name__ == "__main__":
    main()
