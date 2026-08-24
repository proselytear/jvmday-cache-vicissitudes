import { sleep } from 'k6';
import { get, post, PRODUCT_ID } from './lib/http.js';
import { jsonSatisfies, ok } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

export const options = {
  vus: 10,
  duration: __ENV.SERIALIZATION_DURATION || '35s',
  thresholds: {
    http_req_failed: ['rate<0.05'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('12-serialization-release-bug');
  clearCache();
  ok(post(`/api/admin/demo/write-v1-cache/${PRODUCT_ID}`), 'запись старого значения V1');
}

export default function () {
  const response = get(`/api/products/${PRODUCT_ID}/card`);
  ok(response);
  jsonSatisfies(response, 'после старого значения возвращается корректный товар', (body) =>
    body.id === PRODUCT_ID && Number(body.version) > 0);

  const cacheValue = get(`/api/admin/demo/cache-value/product-card/${PRODUCT_ID}`);
  ok(cacheValue, 'значение кэша доступно для проверки');
  jsonSatisfies(cacheValue, 'значение кэша восстановлено до схемы V2', (body) =>
    typeof body.value === 'string' && body.value.includes('"schemaVersion":2'));
  sleep(0.2);
}
