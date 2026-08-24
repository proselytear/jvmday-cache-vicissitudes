import { sleep } from 'k6';
import { get, post, PRODUCT_ID, ACCOUNT_ID, accountHeaders } from './lib/http.js';
import { ok } from './lib/checks.js';
import { reset, scenario, warmCache } from './lib/scenario.js';

export const options = {
  vus: 5,
  duration: '20s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<750'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('15-final-reference');
  warmCache();
  ok(post('/api/admin/demo/seed'), 'исходные данные загружены');
}

export default function () {
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'карточка товара возвращает 2xx');
  ok(get('/api/catalog/pages/1'), 'страница каталога возвращает 2xx');
  ok(get(`/api/accounts/${ACCOUNT_ID}`, accountHeaders('user-a')), 'доступная учетная запись возвращает 2xx');
  ok(get('/api/admin/demo/state'), 'состояние сценария возвращает 2xx');
  sleep(0.2);
}
