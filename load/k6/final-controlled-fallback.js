import { check } from 'k6';
import { Rate } from 'k6/metrics';
import { getFromAppPool, topNProductId } from './lib/http.js';
import { clearCache, dbDelay, reset, scenario } from './lib/scenario.js';

const rejectedByBudget = new Rate('controlled_fallback_rejected');
const RPS = Number(__ENV.CONTROLLED_FALLBACK_RPS || 80);
const KEY_COUNT = Number(__ENV.CONTROLLED_FALLBACK_KEY_COUNT || 1000);

export const options = {
  scenarios: {
    controlled_fallback: {
      executor: 'constant-arrival-rate',
      rate: RPS,
      timeUnit: '1s',
      duration: __ENV.CONTROLLED_FALLBACK_DURATION || '10s',
      preAllocatedVUs: 100,
      maxVUs: 250,
    },
  },
  thresholds: {
    checks: ['rate==1'],
    controlled_fallback_rejected: ['rate>0.20'],
    http_req_failed: ['rate<0.95'],
  },
};

export function setup() {
  reset();
  scenario('15-final-reference');
  dbDelay('product-card', Number(__ENV.CONTROLLED_FALLBACK_DB_DELAY_MS || 400));
  clearCache();
}

export default function () {
  const response = getFromAppPool(`/api/products/${topNProductId(KEY_COUNT)}/card`, {
    tags: { demo_phase: 'CONTROLLED_FALLBACK' },
  });
  const rejected = response.status === 503;
  rejectedByBudget.add(rejected);
  check(response, {
    'запрос выполнен или отклонен ограничителем обращений к БД': (result) =>
      (result.status >= 200 && result.status < 300)
      || (result.status === 503
        && result.headers['Retry-After'] === '1'
        && result.json('error') === 'cache_db_fallback_budget_exhausted'),
  });
}
