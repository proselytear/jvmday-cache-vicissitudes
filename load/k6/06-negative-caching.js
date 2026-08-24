import { sleep } from 'k6';
import http from 'k6/http';
import { get, post } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

const SKU = `negative-demo-${Date.now()}`;

http.setResponseCallback(http.expectedStatuses({ min: 200, max: 399 }, 404));

export const options = {
  vus: 5,
  duration: '12s',
  thresholds: {
    http_req_failed: ['rate<0.10'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('06-negative-caching-bug');
  clearCache();
  status(get(`/api/products/by-sku/${SKU}`), 404, 'первый промах сохранен в кэше');
  ok(post('/api/products', JSON.stringify({ sku: SKU, name: 'Создан после 404', price: 42.42 })), 'товар создан');
}

export default function () {
  status(get(`/api/products/by-sku/${SKU}`), 404, 'ложный 404 из отрицательного кэша');
  sleep(0.3);
}
