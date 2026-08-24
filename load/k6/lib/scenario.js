import { sleep } from 'k6';
import { controlPost } from './http.js';
import { ok } from './checks.js';

export function reset() {
  requireControl(controlPost('/api/admin/demo/reset'), 'сброс состояния');
}

export function seed() {
  requireControl(controlPost('/api/admin/demo/seed'), 'загрузка исходных данных');
}

export function scenario(name) {
  requireControl(controlPost(`/api/admin/demo/scenario/${name}`), `сценарий ${name}`);
}

export function clearCache() {
  requireControl(controlPost('/api/admin/cache/clear'), 'очистка кэша');
}

export function warmCache() {
  requireControl(controlPost('/api/admin/cache/warm'), 'прогрев кэша');
}

export function prewarmProductCards(count = 100) {
  requireControl(
    controlPost(`/api/admin/cache/prewarm-product-cards?count=${count}`),
    `прогрев ${count} карточек товаров`,
  );
}

export function dbDelay(name, ms) {
  requireControl(
    controlPost(`/api/admin/demo/db-delay?scenario=${name}&ms=${ms}`),
    `задержка БД ${name}=${ms} мс`,
  );
}

export function redisMode(mode) {
  requireControl(controlPost(`/api/admin/demo/redis-mode?mode=${mode}`), `режим Redis ${mode}`);
}

export function invalidationFailure(enabled) {
  requireControl(
    controlPost(`/api/admin/demo/invalidation-failure?enabled=${enabled}`),
    `ошибка инвалидации ${enabled}`,
  );
}

export function waitForTtl(seconds = 35) {
  sleep(seconds);
}

function requireControl(responses, label) {
  responses.forEach((response, index) => {
    const instanceLabel = responses.length > 1 ? `${label}, экземпляр ${index + 1}` : label;
    if (!ok(response, instanceLabel)) {
      throw new Error(`${instanceLabel}: ошибка HTTP ${response.status}`);
    }
  });
}
