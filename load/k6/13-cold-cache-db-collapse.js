import { check, sleep } from 'k6';
import { get, topNProductId } from './lib/http.js';
import { ok } from './lib/checks.js';
import {
  clearCache,
  dbDelay,
  prewarmProductCards,
  reset,
  scenario,
} from './lib/scenario.js';

export const options = {
  scenarios: {
    warm_traffic: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.COLD_CACHE_RPS || 120),
      timeUnit: '1s',
      duration: __ENV.WARM_PHASE_DURATION || '20s',
      preAllocatedVUs: 80,
      maxVUs: 200,
      exec: 'warm',
    },
    clear_once: {
      executor: 'shared-iterations',
      vus: 1,
      iterations: 1,
      startTime: __ENV.CLEAR_AT || '22s',
      exec: 'clearOnce',
    },
    cold_traffic: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.COLD_CACHE_RPS || 120),
      timeUnit: '1s',
      duration: __ENV.COLD_PHASE_DURATION || '45s',
      preAllocatedVUs: 120,
      maxVUs: 300,
      startTime: __ENV.COLD_PHASE_START || '25s',
      exec: 'cold',
    },
  },
  thresholds: {
    'http_req_failed{demo_phase:BEFORE_CLEAR}': ['rate<0.01'],
    'http_req_failed{demo_phase:AFTER_CLEAR}': ['rate>0.10'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('13-cold-cache-db-collapse');
  dbDelay('product-card', 0);
  clearCache();
  prewarmProductCards(Number(__ENV.COLD_CACHE_KEY_COUNT || 100));
  dbDelay('product-card', Number(__ENV.COLD_CACHE_DB_DELAY_MS || 600));
}

export function warm() {
  ok(get(`/api/products/${topNProductId(Number(__ENV.COLD_CACHE_KEY_COUNT || 100))}/card`, {
    tags: { demo_phase: 'BEFORE_CLEAR' },
  }));
  sleep(0.03);
}

export function clearOnce() {
  clearCache();
}

export function cold() {
  const response = get(`/api/products/${topNProductId(Number(__ENV.COLD_CACHE_KEY_COUNT || 100))}/card`, {
    tags: { demo_phase: 'AFTER_CLEAR' },
  });
  check(response, {
    'запрос выполнен или показал давление на БД': (result) =>
      (result.status >= 200 && result.status < 300) || (result.status >= 500 && result.status < 600),
  });
  sleep(0.03);
}
