import { sleep } from 'k6';
import http from 'k6/http';
import { PRODUCT_ID, url, jsonHeaders } from './lib/http.js';
import { ok } from './lib/checks.js';

const appA = __ENV.APP_A_URL || 'http://app-a:8080';
const appB = __ENV.APP_B_URL || 'http://app-b:8080';

export const options = {
  scenarios: {
    app_a_reads: { executor: 'constant-vus', vus: 10, duration: '40s', exec: 'readA' },
    app_b_updates: { executor: 'constant-vus', vus: 1, duration: '20s', startTime: '5s', exec: 'updateB' },
  },
  thresholds: { http_req_failed: ['rate<0.05'] },
};

export function setup() {
  ok(http.post(`${appA}/api/admin/demo/reset`), 'app-a reset');
  ok(http.post(`${appA}/api/admin/demo/scenario/11-local-cache-caffeine-bug`), 'app-a local scenario');
  ok(http.post(`${appB}/api/admin/demo/scenario/11-local-cache-caffeine-bug`), 'app-b local scenario');
  ok(http.post(`${appA}/api/admin/cache/clear`), 'clear redis');
  ok(http.get(`${appA}/api/products/${PRODUCT_ID}/card`), 'prime app-a local cache');
}

export function readA() {
  ok(http.get(`${appA}/api/products/${PRODUCT_ID}/card`));
  sleep(0.2);
}

export function updateB() {
  ok(http.patch(`${appB}/api/products/${PRODUCT_ID}`, JSON.stringify({ name: `Updated from app-b ${Date.now()}` }), jsonHeaders()));
  sleep(5);
}

export default function () {
  ok(http.get(url(`/api/products/${PRODUCT_ID}/card`)));
}

