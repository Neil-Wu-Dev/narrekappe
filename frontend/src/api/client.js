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

async function request(path, { method = 'GET', body, signal, workspace } = {}) {
  const headers = { Accept: 'application/json' };
  if (workspace) headers['X-Workspace-Id'] = workspace;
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
    if (data?.code === 'SESSION_REQUIRED' && !(path === '/session' && method === 'GET')) {
      window.dispatchEvent(new Event('narrekappe:session-expired'));
    }
    throw new ApiError(data?.message || data?.detail || `The platform API returned HTTP ${res.status}.`,
      data?.code || 'BACKEND_ERROR', res.status, data?.fields);
  }
  if (res.status === 204) return;
  if (data === null) throw new ApiError('The platform API returned an unexpected response.', 'BACKEND_ERROR');
  return data;
}

const assignments = '/admin/assignments';
const attemptPath = id => '/attempts/' + encodeURIComponent(id);
const editPath = (id, revision) => assignments + '/' + encodeURIComponent(id) + '?revision=' + encodeURIComponent(revision);

export const api = {
  session: signal => request('/session', { signal }),
  register: body => request('/session/register', { method: 'POST', body }),
  login: body => request('/session/login', { method: 'POST', body }),
  logout: () => request('/session', { method: 'DELETE' }),
  renameProfile: name => request('/session', { method: 'PATCH', body: { name } }),
  workspaces: signal => request('/workspaces', { signal }),
  createWorkspace: name => request('/workspaces', { method: 'POST', body: { name } }),
};

export function workspaceApi(workspace) {
  const scoped = (path, options) => request(path, { ...options, workspace });
  return {
    progress: signal => scoped('/progress', { signal }),
    startAttempt: assignmentId => scoped('/attempts', { method: 'POST', body: { assignmentId } }),
    attempt: (id, signal) => scoped(attemptPath(id), { signal }),
    submit: (id, answers, manualCompletion = false) =>
      scoped(attemptPath(id) + '/submission', { method: 'PUT', body: { answers, manualCompletion } }),
    lab: (id, signal) => scoped(attemptPath(id) + '/lab', { signal }),
    labAction: (id, action) => scoped(attemptPath(id) + '/lab/' + action, { method: 'POST' }),
    adminAssignments: signal => scoped(assignments, { signal }),
    publishedAssignments: signal => scoped(assignments + '/published', { signal }),
    createAssignment: body => scoped(assignments, { method: 'POST', body }),
    editAssignment: (id, revision, body) => scoped(editPath(id, revision), { method: 'PUT', body }),
    archiveAssignment: (id, revision) => scoped(editPath(id, revision), { method: 'DELETE' }),
    deleteAssignment: (id, revision) => scoped(assignments + '/' + encodeURIComponent(id) + '/catalog-entry?revision='
      + encodeURIComponent(revision), { method: 'DELETE' }),
    topics: signal => scoped('/admin/topics', { signal }),
    createTopic: name => scoped('/admin/topics', { method: 'POST', body: { name } }),
    deleteTopic: name => scoped('/admin/topics?name=' + encodeURIComponent(name), { method: 'DELETE' }),
    groupProgress: signal => scoped('/admin/progress', { signal }),
    reviewAttempt: (id, signal) => scoped('/admin' + attemptPath(id), { signal }),
    monitoring: signal => scoped('/admin/monitoring', { signal }),
    alerts: signal => scoped('/admin/alerts', { signal }),
    renameWorkspace: name => scoped('/admin/workspace', { method: 'PATCH', body: { name } }),
    deleteWorkspace: () => scoped('/admin/workspace', { method: 'DELETE' }),
    addStudent: email => scoped('/admin/students', { method: 'POST', body: { email } }),
    removeStudents: studentIds => scoped('/admin/students/removal', { method: 'POST', body: { studentIds } }),
    cleanup: signal => scoped('/admin/students/cleanup', { signal }),
  };
}
