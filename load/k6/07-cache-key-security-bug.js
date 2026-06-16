import { sleep } from 'k6';
import { get, ACCOUNT_ID, accountHeaders } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

export const options = {
  vus: 5,
  duration: '30s',
  thresholds: { http_req_failed: ['rate<0.05'] },
};

export function setup() {
  reset();
  scenario('07-cache-key-security-bug');
  clearCache();
  ok(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-a')), 'authorized user primes cache');
}

export default function () {
  status(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-b')), 200, 'unauthorized user gets cached 200');
  sleep(0.2);
}

