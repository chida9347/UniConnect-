import axios from 'axios';

export const TOKEN_KEY = 'uniconnect_token';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  // A sleeping free-tier backend has taken up to 171s to boot (measured in Render logs).
  timeout: 240000,
  headers: {
    Accept: 'application/json',
  },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const status = error?.response?.status;
    const config = error?.config;
    // Retry only safe reads. Never replay a mutation after an ambiguous failure.
    if (status === 503 && config?.method?.toLowerCase() === 'get' && !config.signal?.aborted) {
      const attempts = config._busyRetries || 0;
      const retryAfter = Number(error.response?.headers?.['retry-after'] || 1);
      if (attempts < 2 && Number.isFinite(retryAfter) && retryAfter >= 0 && retryAfter <= 5) {
        config._busyRetries = attempts + 1;
        await new Promise((resolve) => window.setTimeout(resolve, retryAfter * 1000 + Math.random() * 500));
        if (!config.signal?.aborted) return api(config);
      }
    }
    const url = error?.config?.url || '';
    const hadToken = Boolean(error?.config?.headers?.Authorization);
    if (status === 401 && hadToken && !url.includes('/auth/login')) {
      localStorage.removeItem(TOKEN_KEY);
      window.dispatchEvent(new Event('uniconnect:unauthorized'));
    }
    return Promise.reject(error);
  }
);

export default api;
