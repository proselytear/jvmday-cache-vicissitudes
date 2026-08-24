import { get, PRODUCT_ID } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, redisMode } from './lib/scenario.js';

export const options = {
  scenarios: {
    fail_open: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.OUTAGE_FAIL_OPEN_RPS || 15),
      timeUnit: '1s',
      duration: __ENV.OUTAGE_FAIL_OPEN_DURATION || '30s',
      preAllocatedVUs: 10,
      maxVUs: 30,
      exec: 'failOpen',
    },
    enable_fail_closed: {
      executor: 'shared-iterations',
      vus: 1,
      iterations: 1,
      startTime: __ENV.OUTAGE_FAIL_CLOSED_SWITCH_AT || '33s',
      exec: 'enableFailClosed',
    },
    fail_closed: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.OUTAGE_FAIL_CLOSED_RPS || 10),
      timeUnit: '1s',
      duration: __ENV.OUTAGE_FAIL_CLOSED_DURATION || '20s',
      startTime: __ENV.OUTAGE_FAIL_CLOSED_START || '35s',
      preAllocatedVUs: 5,
      maxVUs: 20,
      exec: 'failClosed',
    },
  },
  thresholds: {
    'http_req_failed{scenario:fail_open}': ['rate<0.05'],
    checks: ['rate==1'],
  },
};

export function setup() {
  if ((__ENV.SKIP_OUTAGE_SETUP || 'false') !== 'true') {
    reset();
    scenario('14-redis-outage');
  }
  redisMode('fail-open');
}

export function failOpen() {
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'fail-open возвращает данные из БД');
}

export function enableFailClosed() {
  redisMode('fail-closed');
}

export function failClosed() {
  status(get(`/api/products/${PRODUCT_ID}/card`), 503, 'fail-closed возвращает 503');
}
