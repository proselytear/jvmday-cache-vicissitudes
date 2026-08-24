import { getFromAppPool, skewedProductId } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { dbDelay, reset, scenario } from './lib/scenario.js';

const TARGET_RPS = Number(__ENV.TARGET_RPS || 200);

export const options = {
  scenarios: {
    baseline: {
      executor: 'constant-arrival-rate',
      rate: TARGET_RPS,
      timeUnit: '1s',
      duration: __ENV.BASELINE_DURATION || '2m',
      preAllocatedVUs: Number(__ENV.PREALLOCATED_VUS || 250),
      maxVUs: Number(__ENV.MAX_VUS || 1200),
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(99)<3000'],
  },
};

export function setup() {
  reset();
  scenario('00-baseline-no-cache');
  if (__ENV.BASELINE_DB_DELAY_MS) {
    dbDelay('product-card', Number(__ENV.BASELINE_DB_DELAY_MS));
  }
}

export default function () {
  const productId = skewedProductId();
  const response = getFromAppPool(`/api/products/${productId}/card`);
  ok(response);
  jsonSatisfies(response, 'идентификатор карточки совпадает с запросом', (body) => body.id === productId);
}
