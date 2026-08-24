import { sleep } from 'k6';
import { get, PRODUCT_ID } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, clearCache, warmCache } from './lib/scenario.js';

export const options = {
  scenarios: {
    cold_burst: { executor: 'shared-iterations', vus: 100, iterations: 100, exec: 'cold' },
    warm_once: { executor: 'shared-iterations', vus: 1, iterations: 1, exec: 'warmOnce', startTime: '12s' },
    warm_traffic: { executor: 'constant-vus', vus: 60, duration: '25s', exec: 'warm', startTime: '15s' },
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
}

export function warmOnce() {
  warmCache();
}

export function warm() {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  sleep(0.05);
}
