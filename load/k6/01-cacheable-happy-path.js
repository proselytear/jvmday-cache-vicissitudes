import { sleep } from 'k6';
import { get, PRODUCT_ID } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, warmCache } from './lib/scenario.js';

export const options = {
  stages: [
    { duration: '15s', target: 20 },
    { duration: '45s', target: 80 },
    { duration: '15s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<350'],
  },
};

export function setup() {
  reset();
  scenario('01-cacheable-happy-path');
  warmCache();
}

export default function () {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  sleep(0.05);
}

