import { sleep } from 'k6';
import { get, PRODUCT_ID } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, clearCache, warmCache } from './lib/scenario.js';

export const options = {
  scenarios: {
    cold: { executor: 'constant-vus', vus: 20, duration: '30s', exec: 'cold' },
    warm: { executor: 'constant-vus', vus: 60, duration: '40s', exec: 'warm', startTime: '35s' },
  },
  thresholds: {
    http_req_failed: ['rate<0.02'],
  },
};

export function setup() {
  reset();
  scenario('02-warm-vs-cold-cache');
  clearCache();
}

export function cold() {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  sleep(0.1);
}

export function warm() {
  warmCache();
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  sleep(0.05);
}

