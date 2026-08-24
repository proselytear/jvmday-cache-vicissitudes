import { sleep } from 'k6';
import { get, patch, post, PRODUCT_ID } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { reset, scenario, clearCache, invalidationFailure } from './lib/scenario.js';

export const options = {
  vus: Number(__ENV.INVALIDATION_VUS || 10),
  duration: __ENV.INVALIDATION_DURATION || '20s',
  thresholds: {
    http_req_failed: ['rate<0.05'],
    checks: ['rate==1'],
  },
};

export function setup() {
  reset();
  scenario('05-cache-aside-failure');
  clearCache();
  ok(get(`/api/products/${PRODUCT_ID}/card`), 'прогрев кэша');
  invalidationFailure(true);
  ok(
    patch(`/api/products/${PRODUCT_ID}`, JSON.stringify({ description: `Ошибка удаления ${Date.now()}` })),
    'изменение товара при недоступном удалении из кэша',
  );

  const staleBeforeRepair = get(`/api/admin/demo/check-stale/${PRODUCT_ID}`);
  ok(staleBeforeRepair, 'состояние доступно до восстановления');
  jsonSatisfies(staleBeforeRepair, 'ошибка удаления оставляет устаревшие данные', (body) => body.stale === true);

  const queued = get('/api/admin/demo/outbox');
  ok(queued, 'состояние очереди доступно до восстановления');
  jsonSatisfies(queued, 'надежная инвалидация поставлена в очередь', (body) => body.pending > 0);

  invalidationFailure(false);
  ok(post('/api/admin/demo/outbox/retry'), 'повтор надежной инвалидации');

  const processed = get('/api/admin/demo/outbox');
  ok(processed, 'состояние очереди доступно после восстановления');
  jsonSatisfies(processed, 'надежная инвалидация обработана', (body) => body.pending === 0);

  ok(get(`/api/products/${PRODUCT_ID}/card`), 'прогрев после повтора инвалидации');
  const freshAfterRepair = get(`/api/admin/demo/check-stale/${PRODUCT_ID}`);
  ok(freshAfterRepair, 'актуальное состояние доступно после восстановления');
  jsonSatisfies(freshAfterRepair, 'повтор исправляет неудачное удаление', (body) => body.stale === false);
}

export default function () {
  ok(get(`/api/products/${PRODUCT_ID}/card`));
  const stale = get(`/api/admin/demo/check-stale/${PRODUCT_ID}`);
  ok(stale);
  jsonSatisfies(stale, 'надежная очередь исправляет неудачное удаление', (body) => body.stale === false);
  sleep(0.2);
}
