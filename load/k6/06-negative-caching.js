import { sleep } from 'k6';
import { get, post } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

const SKU = `negative-demo-${Date.now()}`;

export const options = {
  vus: 5,
  duration: '30s',
  thresholds: { http_req_failed: ['rate<0.10'] },
};

export function setup() {
  reset();
  scenario('06-negative-caching-bug');
  clearCache();
  status(get(`/api/products/by-sku/${SKU}`), 404, 'first miss cached');
  ok(post('/api/products', JSON.stringify({ sku: SKU, name: 'Created after 404', price: 42.42 })), 'product created');
}

export default function () {
  status(get(`/api/products/by-sku/${SKU}`), 404, 'false 404 from negative cache');
  sleep(0.3);
}

