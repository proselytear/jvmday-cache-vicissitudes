import http from 'k6/http';

export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
export const PRODUCT_ID = __ENV.PRODUCT_ID || '00000000-0000-0000-0000-000000000001';
export const ACCOUNT_ID = __ENV.ACCOUNT_ID || '11111111-1111-1111-1111-111111111111';
export const APP_A_URL = __ENV.APP_A_URL;
export const APP_B_URL = __ENV.APP_B_URL;
export const USE_APP_POOL = (__ENV.USE_APP_POOL || 'false') === 'true';

export function url(path) {
  return `${BASE_URL}${path}`;
}

export function jsonHeaders(extra = {}) {
  return { headers: { 'Content-Type': 'application/json', ...extra } };
}

export function accountHeaders(userId = 'user-a', tenantId = 'tenant-1', role = 'MANAGER') {
  return jsonHeaders({ 'X-User-Id': userId, 'X-Tenant-Id': tenantId, 'X-Role': role });
}

export function get(path, params = {}) {
  return http.get(url(path), params);
}

export function getFromAppPool(path, params = {}) {
  if (!USE_APP_POOL || !APP_A_URL || !APP_B_URL) {
    return get(path, params);
  }
  const base = Math.random() < 0.5 ? APP_A_URL : APP_B_URL;
  return http.get(`${base}${path}`, params);
}

export function controlPost(path, body = null, params = jsonHeaders()) {
  const bases = [BASE_URL];
  if (USE_APP_POOL) {
    [APP_A_URL, APP_B_URL].filter(Boolean).forEach((base) => {
      if (!bases.includes(base)) {
        bases.push(base);
      }
    });
  }
  return bases.map((base) => http.post(`${base}${path}`, body, params));
}

export function skewedProductId() {
  const hot = Math.random() < 0.65;
  const min = hot ? 1 : 101;
  const max = hot ? 100 : 1000;
  const number = Math.floor(Math.random() * (max - min + 1)) + min;
  return `00000000-0000-0000-0000-${String(number).padStart(12, '0')}`;
}

export function topNProductId(count = 100) {
  const normalizedCount = Math.max(1, Math.min(Number(count) || 100, 1000));
  const number = Math.floor(Math.random() * normalizedCount) + 1;
  return `00000000-0000-0000-0000-${String(number).padStart(12, '0')}`;
}

export function post(path, body = null, params = jsonHeaders()) {
  return http.post(url(path), body, params);
}

export function patch(path, body, params = jsonHeaders()) {
  return http.patch(url(path), body, params);
}
