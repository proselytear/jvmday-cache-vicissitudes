import http from 'k6/http';

export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
export const PRODUCT_ID = __ENV.PRODUCT_ID || '00000000-0000-0000-0000-000000000001';
export const ACCOUNT_ID = __ENV.ACCOUNT_ID || '11111111-1111-1111-1111-111111111111';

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

export function post(path, body = null, params = jsonHeaders()) {
  return http.post(url(path), body, params);
}

export function patch(path, body, params = jsonHeaders()) {
  return http.patch(url(path), body, params);
}

