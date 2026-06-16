import { sleep } from 'k6';
import { get, patch, PRODUCT_ID } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, clearCache, invalidationFailure } from './lib/scenario.js';

export const options = {
  vus: 10,
  duration: '40s',
  thresholds: { http_req_failed: ['rate<0.05'] },
};

export function setup() {
  reset();
  scenario('05-cache-aside-failure');
  clearCache();
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'prime cache');
  invalidationFailure(true);
  patch(`/api/products/${PRODUCT_ID}`, JSON.stringify({ description: `Eviction failed ${Date.now()}` }));
}

export default function () {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  ok(get(`/api/admin/demo/check-stale/${PRODUCT_ID}`));
  sleep(0.2);
}

