import { sleep } from 'k6';
import { get, ACCOUNT_ID, accountHeaders } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

export const options = {
  vus: 5,
  duration: '30s',
  thresholds: { http_req_failed: ['rate<0.20'] },
};

export function setup() {
  reset();
  scenario('08-cache-key-safe-cardinality-tradeoff');
  clearCache();
  ok(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-a')), 'authorized user primes cache');
}

export default function () {
  status(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-b')), 403, 'unauthorized user is rejected');
  sleep(0.2);
}

