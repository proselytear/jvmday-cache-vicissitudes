import { sleep } from 'k6';
import { get, PRODUCT_ID } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, warmCache, clearCache } from './lib/scenario.js';

export const options = {
  scenarios: {
    warm_traffic: { executor: 'constant-arrival-rate', rate: 80, timeUnit: '1s', duration: '30s', preAllocatedVUs: 40, exec: 'warm' },
    cold_traffic: { executor: 'constant-arrival-rate', rate: 120, timeUnit: '1s', duration: '45s', preAllocatedVUs: 80, startTime: '35s', exec: 'cold' },
  },
  thresholds: { http_req_failed: ['rate<0.15'] },
};

export function setup() {
  reset();
  scenario('13-cold-cache-db-collapse');
  warmCache();
}

export function warm() {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  sleep(0.03);
}

export function cold() {
  clearCache();
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  sleep(0.03);
}

