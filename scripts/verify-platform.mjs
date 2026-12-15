import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';

const [origin, ...flags] = process.argv.slice(2);
if (!origin || !flags.includes('--test-database')) {
  throw new Error('Usage: node scripts/verify-platform.mjs http://127.0.0.1:5173 --test-database [--without-orchestrator]');
}

async function request(path, { method = 'GET', cookie, space, body, expected = 200, csrf = true } = {}) {
  const headers = { Accept: 'application/json' };
  if (cookie) headers.Cookie = cookie;
  if (space) headers['X-Workspace-Id'] = space;
  if (method !== 'GET' && csrf) headers['X-Narrekappe-Request'] = '1';
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const res = await fetch(new URL('/api/v1' + path, origin), {
    method, headers, body: body === undefined ? undefined : JSON.stringify(body), signal: AbortSignal.timeout(30000),
  });
  assert.match(res.headers.get('content-type') || '', /json/, `${method} ${path}: expected JSON, got HTTP ${res.status}`);
  const data = await res.json();
  assert.ok([expected].flat().includes(res.status), `${method} ${path}: HTTP ${res.status} ${JSON.stringify(data)}`);
  const setCookie = res.headers.get('set-cookie');
  return { data, status: res.status, setCookie, cookie: setCookie?.split(';', 1)[0] };
}

const run = randomUUID();
const password = 'Verify-' + randomUUID() + 'a1!';
const adminA = { name: 'First Owner', role: 'ADMIN', email: `owner-a-${run}@example.com`, password };
const adminB = { name: 'Second Owner', role: 'ADMIN', email: `owner-b-${run}@example.com`, password };
const student = { name: 'Learning Student', role: 'STUDENT', email: `student-${run}@example.com`, password };
const register = (body, expected = 202) => request('/session/register', { method: 'POST', body, expected });
const login = (record, expected = 200, cookie) => request('/session/login',
  { method: 'POST', body: { email: record.email, password: record.password }, expected, cookie });
const spaces = async cookie => (await request('/workspaces', { cookie })).data;

await request('/session', { expected: 401 });
await request('/assignments', { space: randomUUID(), expected: 401 });
await register({ ...student, email: 'broken' }, 400);
await register({ ...student, name: '   ' }, 400);
await register({ ...student, password: 'weak' }, 400);
await request('/session/register', { method: 'POST', body: student, expected: 403, csrf: false });

await Promise.all([register(adminA), register(adminB)]);
const registered = await register(student);
const duplicate = await register({ ...student, email: student.email.toUpperCase(), name: 'Duplicate', role: 'ADMIN' });
assert.deepEqual(registered.data, duplicate.data);
const unknownFailure = await login({ ...student, email: `unknown-${run}@example.com` }, 401);
const wrongFailure = await login({ ...student, password: 'Incorrect!' }, 401);
assert.deepEqual(wrongFailure.data, unknownFailure.data);

const [{ cookie: a }, { cookie: b }, signed] = await Promise.all([login(adminA), login(adminB), login(student)]);
let token = signed.cookie;
assert.match(signed.setCookie, /HttpOnly/i);
assert.match(signed.setCookie, /SameSite=Strict/i);
assert.equal(signed.data.role, 'STUDENT');
assert.equal(signed.data.name, student.name);
assert.ok(!('passwordHash' in signed.data) && !('password' in signed.data));
const rotated = await login({ ...student, email: ' ' + student.email.toUpperCase() + ' ' }, 200, token);
assert.notEqual(rotated.cookie, token);
await request('/session', { cookie: token, expected: 401 });
token = rotated.cookie;
assert.deepEqual(await spaces(token), []);
await request('/session', { cookie: token, method: 'PATCH', body: { name: ' ' }, expected: 400 });
const renamed = (await request('/session', { cookie: token, method: 'PATCH', body: { name: '  Updated Student  ' } })).data;
assert.equal(renamed.id, signed.data.id);
assert.equal(renamed.name, 'Updated Student');

const [listA, listB] = await Promise.all([spaces(a), spaces(b)]);
assert.equal(listA.length, 1);
assert.equal(listB.length, 1);
const spaceA = listA[0].id;
const spaceB = listB[0].id;
assert.notEqual(spaceA, spaceB);
const scopedA = { cookie: a, space: spaceA };
const scopedB = { cookie: b, space: spaceB };
const studentA = { cookie: token, space: spaceA };
const studentB = { cookie: token, space: spaceB };
await request('/admin/workspace', { ...scopedA, method: 'PATCH', body: { name: 'Space Alpha' } });
await request('/admin/workspace', { ...scopedB, method: 'PATCH', body: { name: 'Space Beta' } });
await request('/admin/students', { ...scopedA, method: 'POST', body: { email: adminB.email }, expected: 404 });
await request('/admin/students', { ...scopedA, method: 'POST', body: { email: `missing-${run}@example.com` }, expected: 404 });

const add = (scope, expected = 200) => request('/admin/students',
  { ...scope, method: 'POST', body: { email: student.email }, expected });
const competing = await Promise.all([add(scopedA, [200, 409]), add(scopedA, [200, 409])]);
assert.deepEqual(competing.map(result => result.status).sort(), [200, 409]);
assert.equal((await spaces(token))[0].ownerName, adminA.name);
await request('/assignments', { ...studentB, expected: 404 });
await request('/admin/assignments', { ...studentA, expected: 403 });
await request('/admin/progress', { cookie: a, space: spaceB, expected: 404 });
await request('/admin/monitoring', { cookie: b, space: spaceA, expected: 404 });
await request('/admin/alerts', { cookie: a, space: spaceB, expected: 404 });
await request('/admin/students', { ...studentA, method: 'POST', body: { email: student.email }, expected: 403 });

const base = { description: 'Review good password practices.', material: 'Use a unique password.',
  topic: 'Account Security', difficulty: 'EASY', type: 'THEORY', estimatedMinutes: 10,
  templateId: null, published: true, questions: [
    { prompt: 'What should each account have?', type: 'SHORT_ANSWER', options: [], correctAnswer: 'A unique password', points: 4 },
  ],
};
const create = async (scope, body) => (await request('/admin/assignments', { ...scope, method: 'POST', body, expected: 201 })).data;
const exerciseA = await create(scopedA, { ...base, title: 'Alpha Theory' });
const exerciseB = await create(scopedB, { ...base, title: 'Beta Theory' });
await request('/admin/assignments/' + exerciseA.id + '?revision=' + exerciseA.revisionId,
  { ...scopedB, method: 'PUT', body: exerciseA.content, expected: 404 });
const start = (scope, assignmentId, expected) => request('/attempts',
  { ...scope, method: 'POST', body: { assignmentId }, expected });
await start(studentA, exerciseB.id, 404);
const attemptsA = await Promise.all([start(studentA, exerciseA.id), start(studentA, exerciseA.id)]);
const attemptA = attemptsA[0].data.attempt.id;
assert.equal(attemptA, attemptsA[1].data.attempt.id);
assert.ok(attemptsA[0].data.assignment.questions.every(question => !('correctAnswer' in question)));
const question = exerciseA.content.questions[0];
const edit = await request('/admin/assignments/' + exerciseA.id + '?revision=' + exerciseA.revisionId,
  { ...scopedA, method: 'PUT', body: { ...exerciseA.content, questions: [{ ...question, correctAnswer: 'Updated answer', points: 9 }] } });
assert.notEqual(edit.data.revisionId, exerciseA.revisionId);
const submit = (scope, id, answers, expected) => request('/attempts/' + id + '/submission',
  { ...scope, method: 'PUT', body: { answers, manualCompletion: false }, expected });
const oldScore = (await submit(studentA, attemptA, { [question.id]: question.correctAnswer })).data.attempt;
assert.equal(oldScore.score, 4);
assert.equal(oldScore.maxScore, 4);

await add(scopedB);
assert.deepEqual((await spaces(token)).map(space => space.name), ['Space Alpha', 'Space Beta']);
assert.deepEqual((await request('/assignments', studentA)).data.map(item => item.id), [exerciseA.id]);
assert.deepEqual((await request('/assignments', studentB)).data.map(item => item.id), [exerciseB.id]);
const attemptB = (await start(studentB, exerciseB.id)).data.attempt.id;
assert.notEqual(attemptA, attemptB);
const progress = async scope => (await request('/progress', scope)).data;
const members = async scope => (await request('/admin/progress', scope)).data;
assert.equal((await progress(studentA)).completed, 1);
assert.equal((await progress(studentB)).completed, 0);
assert.equal((await members(scopedA))[0].attempts[0].id, attemptA);
assert.equal((await members(scopedA))[0].name, 'Updated Student');
assert.equal((await members(scopedB))[0].attempts[0].id, attemptB);
await request('/attempts/' + attemptA, { ...studentB, expected: 404 });
await submit(studentB, attemptA, {}, 404);

const practical = await create(scopedA, { ...base, title: 'Alpha Practical', type: 'PRACTICAL',
  templateId: 'test-template', questions: [] });
const labId = (await start(studentA, practical.id)).data.attempt.id;
await request('/attempts/' + labId + '/lab', { ...scopedB, expected: 404 });
await request('/attempts/' + labId + '/lab/start', { ...studentB, method: 'POST', expected: 404 });
if (flags.includes('--without-orchestrator')) {
  for (const path of ['/admin/monitoring', '/admin/alerts', '/attempts/' + labId + '/lab']) {
    const { data } = await request(path, { ...scopeForPath(path), expected: 503 });
    assert.equal(data.code, 'ORCHESTRATOR_NOT_CONFIGURED');
  }
}

const offboarded = await request('/admin/students/' + signed.data.id, { ...scopedA, method: 'DELETE' });
assert.equal(offboarded.data.cleanupPending, false);
assert.deepEqual(await members(scopedA), []);
assert.deepEqual((await spaces(token)).map(space => space.id), [spaceB]);
for (const path of ['/assignments', '/progress', '/attempts/' + attemptA, '/attempts/' + labId + '/lab']) {
  await request(path, { ...studentA, expected: 404 });
}
await start(studentA, exerciseA.id, 404);
await submit(studentA, attemptA, {}, 404);
await request('/attempts/' + labId + '/lab/start', { ...studentA, method: 'POST', expected: 404 });
assert.equal((await request('/session', { cookie: token })).data.id, signed.data.id);
assert.equal((await progress(studentB)).attempts[0].id, attemptB);
await add(scopedA);
await add(scopedA, 409);
assert.equal((await start(studentA, exerciseA.id)).data.attempt.id, attemptA);
assert.equal((await progress(studentA)).completed, 1);
assert.equal((await members(scopedA))[0].completed, 1);
assert.equal((await progress(studentB)).completed, 0);
await request('/session', { cookie: token, method: 'DELETE' });
await request('/session', { cookie: token, expected: 401 });
await request('/progress', { ...studentA, expected: 401 });

const rateTarget = { ...student, email: `rate-check-${run}@example.com` };
for (let i = 0; i < 12; i++) await login(rateTarget, 401);
await login(rateTarget, 429);

console.log('Passed: real registration and sessions, duplicate normalization, profile, onboarding, two-space isolation, theory grading, offboarding, re-onboarding, lab authorization, logout and rate limiting.');

function scopeForPath(path) {
  return path.startsWith('/admin') ? scopedA : studentA;
}
