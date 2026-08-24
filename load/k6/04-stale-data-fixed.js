import { sleep } from 'k6';
import { get, patch, PRODUCT_ID } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { reset, scenario, clearCache } from './lib/scenario.js';

export const options = {
  vus: Number(__ENV.STALE_FIXED_VUS || 10),
  duration: __ENV.STALE_FIXED_DURATION || '20s',
  thresholds: {
    http_req_failed: ['rate<0.02'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('04-stale-data-fixed');
  clearCache();
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'прогрев кэша');
  ok(patch(`/api/products/${PRODUCT_ID}`, JSON.stringify({ name: `Актуальный ${Date.now()}` })), 'изменение товара');
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'прогрев после инвалидации');
}

export default function () {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  const stale = get(`/api/admin/demo/check-stale/${PRODUCT_ID}`);
  ok(stale);
  jsonSatisfies(stale, 'удаление после фиксации не допускает устаревшее чтение', (body) => body.stale === false);
  sleep(0.2);
}
