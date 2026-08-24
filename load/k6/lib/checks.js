import { check } from 'k6';

export function ok(response, label = 'статус 2xx') {
  return check(response, {
    [label]: (r) => r.status >= 200 && r.status < 300,
  });
}

export function status(response, expected, label = `статус ${expected}`) {
  return check(response, {
    [label]: (r) => r.status === expected,
  });
}

export function hasBody(response, label = 'ответ содержит тело') {
  return check(response, {
    [label]: (r) => Boolean(r.body && r.body.length > 0),
  });
}

export function jsonSatisfies(response, label, predicate) {
  return check(response, {
    [label]: (r) => {
      try {
        return predicate(r.json());
      } catch (_) {
        return false;
      }
    },
  });
}
