import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 10,
  duration: '30s',
  thresholds: {
    http_req_duration: ['p(95)<600'],
  },
};

const BASE = __ENV.BASE_URL || 'http://localhost:8079';
const TOKEN = __ENV.TOKEN || '';

export default function () {
  const params = { headers: { Authorization: `Bearer ${TOKEN}` } };
  const res = http.get(`${BASE}/api/public/books?page=0&size=10`, params);
  check(res, { 'status 200': (r) => r.status === 200 });
  sleep(1);
}
