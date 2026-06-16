import { sleep } from 'k6';
import { get, PRODUCT_ID } from './lib/http.js';
import { ok, hasBody } from './lib/checks.js';
import { reset, scenario } from './lib/scenario.js';

export const options = {
  stages: [
    { duration: '20s', target: 20 },
    { duration: '40s', target: 60 },
    { duration: '20s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1500'],
  },
};

export function setup() {
  reset();
  scenario('00-baseline-no-cache');
}

export default function () {
  const response = get(`/api/products/${PRODUCT_ID}/card`);
  ok(response);
  hasBody(response);
  sleep(0.1);
}

