import { check, sleep } from 'k6';
import http from 'k6/http';
import { Rate } from 'k6/metrics';
import { PRODUCT_ID, jsonHeaders } from './lib/http.js';
import { ok } from './lib/checks.js';

const appA = __ENV.APP_A_URL || 'http://app-a:8080';
const appB = __ENV.APP_B_URL || 'http://app-b:8080';
const updateVerified = new Rate('local_cache_update_verified');
const divergenceVerified = new Rate('local_cache_divergence_verified');

export const options = {
  scenarios: {
    app_a_reads: { executor: 'constant-vus', vus: 10, duration: __ENV.LOCAL_CACHE_DURATION || '25s', exec: 'readA' },
    app_b_update: { executor: 'shared-iterations', vus: 1, iterations: 1, startTime: '5s', exec: 'updateB' },
    verify_divergence: { executor: 'shared-iterations', vus: 1, iterations: 1, startTime: '10s', exec: 'verifyDivergence' },
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    checks: ['rate>0.99'],
    local_cache_update_verified: ['rate==1'],
    local_cache_divergence_verified: ['rate==1'],
  },
};

export function setup() {
  requireOk(http.post(`${appA}/api/admin/demo/reset`), 'сброс app-a');
  requireOk(http.post(`${appA}/api/admin/demo/scenario/11-local-cache-caffeine-bug`), 'локальный сценарий app-a');
  requireOk(http.post(`${appB}/api/admin/demo/scenario/11-local-cache-caffeine-bug`), 'локальный сценарий app-b');
  requireOk(http.post(`${appA}/api/admin/cache/clear`), 'очистка Redis');
  const primed = requireOk(http.get(`${appA}/api/products/${PRODUCT_ID}/card`), 'прогрев локального кэша app-a');
  return { initialVersion: primed.json('version') };
}

export function readA() {
  ok(http.get(`${appA}/api/products/${PRODUCT_ID}/card`));
  sleep(0.2);
}

export function updateB(data) {
  const response = http.patch(
    `${appB}/api/products/${PRODUCT_ID}`,
    JSON.stringify({ name: `Изменено через app-b ${Date.now()}` }),
    jsonHeaders(),
  );
  ok(response, 'изменение через app-b выполнено');
  const committed = check(response, {
    'app-b зафиксировал новую версию': (r) => Number(r.json('version')) > Number(data.initialVersion),
  });
  updateVerified.add(committed);
}

export function verifyDivergence() {
  const appAResponse = http.get(`${appA}/api/products/${PRODUCT_ID}/card`);
  const appBResponse = http.get(`${appB}/api/products/${PRODUCT_ID}/card`);
  const staleProbe = http.get(`${appA}/api/admin/demo/check-local-stale/${PRODUCT_ID}`);
  ok(appAResponse, 'чтение через app-a выполнено');
  ok(appBResponse, 'чтение через app-b выполнено');
  ok(staleProbe, 'явная проверка локального кэша app-a выполнена');
  const diverged = check({ appAResponse, appBResponse, staleProbe }, {
    'app-a отдает старое локальное значение, а app-b видит новую версию': ({ appAResponse: a, appBResponse: b, staleProbe: probe }) =>
      Number(a.json('version')) < Number(b.json('version'))
      && probe.json('stale') === true
      && Number(probe.json('cacheVersion')) === Number(a.json('version'))
      && Number(probe.json('dbVersion')) === Number(b.json('version')),
  });
  divergenceVerified.add(diverged);
}

function requireOk(response, label) {
  if (!ok(response, label)) {
    throw new Error(`${label}: ошибка HTTP ${response.status}`);
  }
  return response;
}
