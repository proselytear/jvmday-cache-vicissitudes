import { sleep } from 'k6';
import { get, ACCOUNT_ID, accountHeaders } from './lib/http.js';
import { ok, status } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

export const options = {
  vus: 5,
  duration: __ENV.SECURITY_DURATION || '30s',
  thresholds: {
    http_req_failed: ['rate<0.05'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('07-cache-key-security-bug');
  clearCache();
  ok(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-a')), 'пользователь с доступом прогревает кэш');
}

export default function () {
  status(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-b')), 200, 'пользователь без доступа получает сохраненный ответ 200');
  sleep(0.2);
}
