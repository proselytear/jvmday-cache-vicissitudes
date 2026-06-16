import { sleep } from 'k6';
import { get, post, PRODUCT_ID } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

export const options = {
  vus: 10,
  duration: '35s',
  thresholds: { http_req_failed: ['rate<0.05'] },
};

export function setup() {
  reset();
  scenario('12-serialization-release-bug');
  clearCache();
  ok(post(`/api/admin/demo/write-v1-cache/${PRODUCT_ID}`), 'write legacy v1 cache');
}

export default function () {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  sleep(0.2);
}

