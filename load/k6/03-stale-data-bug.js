import { sleep } from 'k6';
import { get, patch, PRODUCT_ID } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

export const options = {
  vus: 10,
  duration: __ENV.STALE_DURATION || '20s',
  thresholds: {
    http_req_failed: ['rate<0.05'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('03-stale-data-bug');
  clearCache();
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'прогрев кэша');
  ok(patch(`/api/products/${PRODUCT_ID}`, JSON.stringify({ name: `Устаревший ${Date.now()}` })), 'изменение товара');
}

export default function () {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  const stale = get(`/api/admin/demo/check-stale/${PRODUCT_ID}`);
  ok(stale);
  jsonSatisfies(stale, 'товар в кэше устарел', (body) => body.stale === true && body.cacheVersion < body.dbVersion);
  sleep(0.2);
}
