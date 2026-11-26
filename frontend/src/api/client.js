const base = '/api/v1';

export class ApiError extends Error {
  constructor(message, code, status, fields = {}) {
    super(message);
    this.name = 'ApiError';
    this.code = code;
    this.status = status;
    this.fields = fields;
  }
}

async function request(path, { method = 'GET', body, signal } = {}) {
  const headers = { Accept: 'application/json' };
  if (method !== 'GET') headers['X-Narrekappe-Request'] = '1';
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const timeout = AbortSignal.timeout(30000);
  const requestSignal = signal ? AbortSignal.any([signal, timeout]) : timeout;
  let res;
  try {
    res = await fetch(base + path, { method, credentials: 'same-origin', headers, signal: requestSignal,
      body: body === undefined ? undefined : JSON.stringify(body) });
  } catch (error) {
    if (signal?.aborted) throw error;
    if (timeout.aborted) throw new ApiError('The platform API request timed out.', 'BACKEND_TIMEOUT');
    throw new ApiError('The platform API could not be reached.', 'BACKEND_UNREACHABLE');
  }
  let data = null;
  if (res.headers.get('content-type')?.includes('json')) {
    try {
      data = await res.json();
    } catch (error) {
      if (signal?.aborted) throw error;
      throw new ApiError('The platform API response could not be read.', 'BACKEND_ERROR', res.status);
    }
  }
  if (!res.ok) {
    throw new ApiError(data?.message || data?.detail || `The platform API returned HTTP ${res.status}.`,
      data?.code || 'BACKEND_ERROR', res.status, data?.fields);
  }
  if (data === null) throw new ApiError('The platform API returned an unexpected response.', 'BACKEND_ERROR');
  return data;
}

const assignments = '/admin/assignments';
const attemptPath = id => '/attempts/' + encodeURIComponent(id);
const editPath = (id, revision) => assignments + '/' + encodeURIComponent(id) + '?revision=' + encodeURIComponent(revision);

export const api = {
  session: signal => request('/session', { signal }),
  selectMode: mode => request('/session', { method: 'POST', body: { mode } }),
  assignments: signal => request('/assignments', { signal }),
  progress: signal => request('/progress', { signal }),
  startAttempt: assignmentId => request('/attempts', { method: 'POST', body: { assignmentId } }),
  attempt: (id, signal) => request(attemptPath(id), { signal }),
  submit: (id, answers, manualCompletion = false) =>
    request(attemptPath(id) + '/submission', { method: 'PUT', body: { answers, manualCompletion } }),
  lab: (id, signal) => request(attemptPath(id) + '/lab', { signal }),
  labAction: (id, action) => request(attemptPath(id) + '/lab/' + action, { method: 'POST' }),
  adminAssignments: signal => request(assignments, { signal }),
  createAssignment: body => request(assignments, { method: 'POST', body }),
  editAssignment: (id, revision, body) => request(editPath(id, revision), { method: 'PUT', body }),
  archiveAssignment: (id, revision) => request(editPath(id, revision), { method: 'DELETE' }),
  groupProgress: signal => request('/admin/progress', { signal }),
  monitoring: signal => request('/admin/monitoring', { signal }),
  alerts: signal => request('/admin/alerts', { signal }),
};

