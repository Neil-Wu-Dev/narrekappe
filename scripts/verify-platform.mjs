import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';

const [origin, ...flags] = process.argv.slice(2);
if (!origin || !flags.includes('--test-database')) {
  throw new Error('Usage: node scripts/verify-platform.mjs http://127.0.0.1:5173 --test-database [--without-orchestrator]');
}

async function request(path, { method = 'GET', cookie, body, expected = 200 } = {}) {
  const headers = { Accept: 'application/json' };
  if (cookie) headers.Cookie = cookie;
  if (method !== 'GET') headers['X-Narrekappe-Request'] = '1';
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const res = await fetch(new URL('/api/v1' + path, origin), {
    method, body: body === undefined ? undefined : JSON.stringify(body), headers, signal: AbortSignal.timeout(20000),
  });
  assert.equal(res.status, expected, `${method} ${path}: ${res.status !== expected ? await res.text() : ''}`);
  assert.match(res.headers.get('content-type'), /json/);
  return { data: await res.json(), cookie: res.headers.get('set-cookie')?.split(';', 1)[0] };
}

const signIn = (mode, cookie) => request('/session', { method: 'POST', cookie, body: { mode } });
const id = randomUUID();
const questionId = randomUUID();
const { cookie: admin } = await signIn('ADMIN');
const built = {
  title: 'Theory verification ' + id, description: 'Review good password practices.',
  material: 'Each account should have a unique password.', topic: 'Account Security',
  difficulty: 'EASY', type: 'THEORY', estimatedMinutes: 10, templateId: null, published: false, questions: [],
};
const adminPath = '/admin/assignments';
const edit = (assignment, body, expected = 200) => request(
  adminPath + '/' + assignment.id + '?revision=' + assignment.revisionId,
  { method: 'PUT', body, cookie: admin, expected },
);
const { data: draft } = await request(adminPath, { method: 'POST', cookie: admin, body: built, expected: 201 });
const content = { ...built, published: true, questions: [
  { id: questionId, prompt: 'What should each account have?', type: 'SHORT_ANSWER', options: [], correctAnswer: 'A unique password', points: 4 },
  { id: randomUUID(), prompt: 'Which choice helps prevent reuse?', type: 'MULTIPLE_CHOICE',
    options: ['Unique credentials', 'Shared credentials'], correctAnswer: 'Unique credentials', points: 2 },
] };
const { data: published } = await edit(draft, content);

const students = await Promise.all(Array.from({ length: 30 }, () => signIn('STUDENT')));
assert.equal(new Set(students.map(student => student.data.studentId)).size, 30);
await Promise.all(students.map(async ({ cookie, data }) => {
  assert.equal((await request('/session', { cookie })).data.studentId, data.studentId);
  const catalog = (await request('/assignments', { cookie })).data;
  assert.ok(catalog.some(item => item.id === draft.id));
  assert.ok(catalog.every(item => !JSON.stringify(item).includes('correctAnswer')));
}));
const working = await Promise.all(students.slice(0, 5).map(async ({ cookie }) => {
  const start = () => request('/attempts', { method: 'POST', cookie, body: { assignmentId: draft.id } });
  const attempts = await Promise.all([start(), start()]);
  const view = attempts[0].data;
  assert.equal(view.attempt.id, attempts[1].data.attempt.id);
  assert.ok(view.assignment.questions.every(item => !Object.hasOwn(item, 'correctAnswer')));
  assert.equal((await request('/progress', { cookie })).data.inProgress, 1);
  return { cookie, view };
}));
assert.equal(new Set(working.map(item => item.view.attempt.id)).size, 5);
await request('/attempts/' + working[0].view.attempt.id, { cookie: students[29].cookie, expected: 404 });
await request(adminPath, { cookie: students[29].cookie, expected: 403 });

const edited = { ...content, questions: [{ ...content.questions[0], correctAnswer: 'Different answer', points: 7 }, content.questions[1]] };
const { data: revision } = await edit(published, edited);
await edit(published, content, 409);
const stored = (await request(adminPath, { cookie: admin })).data.find(item => item.id === draft.id);
assert.equal(stored.content.questions[0].correctAnswer, 'Different answer');
assert.equal(stored.content.questions[1].options.length, 2);

await Promise.all(working.map(async ({ cookie, view }) => {
  const { data } = await request('/attempts/' + view.attempt.id + '/submission', {
    method: 'PUT', cookie, body: { answers: { [questionId]: 'A unique password',
      [content.questions[1].id]: 'Unique credentials' }, manualCompletion: false },
  });
  assert.equal(data.attempt.score, 6);
  assert.equal(data.attempt.maxScore, 6);
  assert.equal((await request('/progress', { cookie })).data.completed, 1);
}));
const group = (await request('/admin/progress', { cookie: admin })).data;
assert.equal(group.filter(student => students.slice(0, 5).some(item => item.data.studentId === student.studentId) && student.completed === 1).length, 5);

if (flags.includes('--without-orchestrator')) {
  for (const path of ['/admin/monitoring', '/admin/alerts']) {
    const { data } = await request(path, { cookie: admin, expected: 503 });
    assert.equal(data.code, 'ORCHESTRATOR_NOT_CONFIGURED');
  }
}

await request(adminPath + '/' + draft.id + '?revision=' + revision.revisionId, { method: 'DELETE', cookie: admin });
assert.ok(!(await request('/assignments', { cookie: working[0].cookie })).data.some(item => item.id === draft.id));
assert.equal((await request('/attempts/' + working[0].view.attempt.id, { cookie: working[0].cookie })).data.attempt.score, 6);
console.log('Passed: 30 concurrent guest sessions, 5 simultaneous theory attempts, duplicate start protection, grading, revision history and permissions.');
if (flags.includes('--without-orchestrator')) console.log('Passed: unconfigured monitoring and alerts return explicit HTTP 503 responses.');

