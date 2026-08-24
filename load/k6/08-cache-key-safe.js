import { sleep } from 'k6';
import http from 'k6/http';
import { get, ACCOUNT_ID, accountHeaders } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

http.setResponseCallback(http.expectedStatuses({ min: 200, max: 399 }, 403));

export const options = {
  vus: 5,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.20'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('08-cache-key-safe-cardinality-tradeoff');
  clearCache();
  ok(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-a')), 'пользователь с доступом прогревает кэш');
}

export default function () {
  status(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-b')), 403, 'пользователь без доступа получает отказ');
  sleep(0.2);
}
