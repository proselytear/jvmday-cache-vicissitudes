import { sleep } from 'k6';
import { post } from './lib/http.js';
import { ok, jsonSatisfies } from './lib/checks.js';
import { reset } from './lib/scenario.js';

export const options = {
  scenarios: {
    stale_repopulation: {
      executor: 'shared-iterations',
      vus: 1,
      iterations: 3,
      exec: 'unsafeRace',
    },
    version_fence: {
      executor: 'shared-iterations',
      vus: 1,
      iterations: 3,
      startTime: '8s',
      exec: 'protectedRace',
    },
  },
  thresholds: {
    checks: ['rate==1'],
    http_req_failed: ['rate==0'],
  },
};

export function setup() {
  reset();
}

export function unsafeRace() {
  const response = post('/api/admin/demo/cache-aside-race?versionFence=false');
  ok(response, 'опасный вариант гонки возвращает 2xx');
  jsonSatisfies(response, 'устаревшее значение возвращается после удаления', (body) => (
    body.stale === true
      && body.cachedVersion === body.readerLoadedVersion
      && body.committedVersion > body.readerLoadedVersion
  ));
  sleep(0.2);
}

export function protectedRace() {
  const response = post('/api/admin/demo/cache-aside-race?versionFence=true');
  ok(response, 'вариант с барьером версий возвращает 2xx');
  jsonSatisfies(response, 'барьер версий отклоняет устаревшую запись', (body) => (
    body.stale === false
      && body.stalePutRejected === true
      && body.committedVersion > body.readerLoadedVersion
  ));
  sleep(0.2);
}
