import { getFromAppPool, skewedProductId } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { reset, scenario, warmCache } from './lib/scenario.js';

const TARGET_RPS = Number(__ENV.TARGET_RPS || 200);

export const options = {
  scenarios: {
    warm_cache: {
      executor: 'constant-arrival-rate',
      rate: TARGET_RPS,
      timeUnit: '1s',
      duration: __ENV.CACHE_DURATION || '90s',
      preAllocatedVUs: Number(__ENV.PREALLOCATED_VUS || 150),
      maxVUs: Number(__ENV.MAX_VUS || 600),
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(99)<350'],
  },
};

export function setup() {
  reset();
  scenario('01-cacheable-happy-path');
  warmCache();
}

export default function () {
  const productId = skewedProductId();
  const response = getFromAppPool(`/api/products/${productId}/card`);
  ok(response);
  jsonSatisfies(response, 'идентификатор карточки из кэша совпадает с запросом', (body) => body.id === productId);
}
