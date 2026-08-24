import { getFromAppPool, skewedProductId } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { clearCache, prewarmProductCards, reset, scenario } from './lib/scenario.js';

const TARGET_RPS = Number(__ENV.TARGET_RPS || 200);

export const options = {
  scenarios: {
    before: {
      executor: 'constant-arrival-rate',
      rate: TARGET_RPS,
      timeUnit: '1s',
      duration: __ENV.BEFORE_DURATION || '2m',
      preAllocatedVUs: 250,
      maxVUs: 1200,
      exec: 'before',
    },
    enable_cache: {
      executor: 'shared-iterations',
      vus: 1,
      iterations: 1,
      startTime: __ENV.SWITCH_AT || '2m5s',
      exec: 'enableCache',
    },
    after: {
      executor: 'constant-arrival-rate',
      rate: TARGET_RPS,
      timeUnit: '1s',
      duration: __ENV.AFTER_DURATION || '90s',
      startTime: __ENV.AFTER_START || '2m20s',
      preAllocatedVUs: 150,
      maxVUs: 600,
      exec: 'after',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    checks: ['rate>0.99'],
  },
};

export function setup() {
  reset();
  scenario('00-baseline-no-cache');
}

function productCard() {
  const productId = skewedProductId();
  const response = getFromAppPool(`/api/products/${productId}/card`);
  ok(response);
  jsonSatisfies(response, 'идентификатор карточки совпадает с запросом', (body) => body.id === productId);
}

export function before() {
  productCard();
}

export function enableCache() {
  scenario('01-cacheable-happy-path');
  clearCache();
  prewarmProductCards(Number(__ENV.PREWARM_COUNT || 100));
}

export function after() {
  productCard();
}
