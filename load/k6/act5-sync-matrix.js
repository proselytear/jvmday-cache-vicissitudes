import http from 'k6/http';
import { sleep } from 'k6';
import { getFromAppPool, post } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { reset, scenario } from './lib/scenario.js';

const MODE = __ENV.STAMPEDE_MODE || 'non-locking-sync-false';
const CACHE_BY_MODE = {
  'non-locking-sync-false': 'catalog-sync-false',
  'non-locking-sync-true': 'catalog-sync-true',
  'locking-sync-true': 'catalog-locking-sync',
  'per-key-guard': 'catalog-page',
};
const METRIC_PRIME_WAIT_SECONDS = Number(__ENV.STAMPEDE_METRIC_PRIME_WAIT_SECONDS || 16);

function experimentPath(page) {
  return `/api/catalog/experiments/${MODE}/pages/${page}`;
}

export const options = {
  scenarios: {
    hot_key: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.STAMPEDE_RPS || 120),
      timeUnit: '1s',
      duration: __ENV.STAMPEDE_DURATION || '20s',
      preAllocatedVUs: 80,
      maxVUs: 200,
    },
  },
  thresholds: {
    checks: ['rate>0.99'],
  },
};

export function setup() {
  reset();
  scenario(MODE === 'non-locking-sync-false' ? '09-cache-stampede-bug' : '10-cache-stampede-protected');
  const cacheName = CACHE_BY_MODE[MODE];
  if (!cacheName) {
    throw new Error(`Неизвестный STAMPEDE_MODE: ${MODE}`);
  }

  const bases = (__ENV.USE_APP_POOL || 'false') === 'true'
    ? [__ENV.APP_A_URL, __ENV.APP_B_URL].filter(Boolean)
    : [__ENV.BASE_URL];
  bases.forEach((base, index) => {
    ok(post(`/api/admin/cache/evict/${cacheName}`), `очистка перед прогревом ${cacheName} ${index + 1}`);
    ok(http.get(`${base}${experimentPath(1)}`), `подготовка метрик ${MODE}, приложение ${index + 1}`);
  });
  sleep(METRIC_PRIME_WAIT_SECONDS);
  ok(post(`/api/admin/cache/evict/${cacheName}`), `очистка ${cacheName}`);
}

export default function () {
  const page = Math.random() < 0.1 ? 2 : 1;
  const response = getFromAppPool(experimentPath(page));
  ok(response, `${MODE}: получен ответ каталога`);
  jsonSatisfies(response, `${MODE}: получена запрошенная страница`, (body) => body.page === page && body.items.length > 0);
}
