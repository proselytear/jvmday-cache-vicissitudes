import { sleep } from 'k6';
import { get, PRODUCT_ID } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, redisMode } from './lib/scenario.js';

export const options = {
  scenarios: {
    fail_open: { executor: 'constant-vus', vus: 20, duration: '30s', exec: 'failOpen' },
    fail_closed: { executor: 'constant-vus', vus: 10, duration: '20s', startTime: '35s', exec: 'failClosed' },
  },
  thresholds: { http_req_failed: ['rate<0.60'] },
};

export function setup() {
  reset();
  scenario('14-redis-outage');
  redisMode('fail-open');
}

export function failOpen() {
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'fail-open returns DB fallback');
  sleep(0.1);
}

export function failClosed() {
  redisMode('fail-closed');
  status(get(`/api/products/${PRODUCT_ID}/card`), 503, 'fail-closed returns 503');
  sleep(0.2);
}

