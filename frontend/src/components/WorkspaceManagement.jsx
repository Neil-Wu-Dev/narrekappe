import { useState } from 'react';
import { ErrorMessage, percent, ProgressBar, Resource } from './Common';
import { useResource } from '../hooks/useResource';

export function WorkspaceName({ workspace, api, onUpdated }) {
  const [name, setName] = useState(workspace.name);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [saved, setSaved] = useState('');
  async function save(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setSaved('');
    try {
      const updated = await api.renameWorkspace(name);
      setName(updated.name);
      setSaved('Workspace name updated.');
      onUpdated();
    } catch (problem) {
      setError(problem);
    } finally {
      setBusy(false);
    }
  }
  return <details className="panel portal-panel workspace-settings">
    <summary>Workspace Settings</summary>
    <form className="portal-form" onSubmit={save}>
      <label>Workspace name<input required maxLength={100} value={name} onChange={event => setName(event.target.value)} /></label>
      <ErrorMessage error={error} />
      {saved && <p role="status" className="notice good">{saved}</p>}
      <button className="button compact" disabled={busy}>{busy ? 'Saving…' : 'Save Workspace Name'}</button>
    </form>
  </details>;
}

export function StudentManagement({ api, progress }) {
  const cleanup = useResource(api.cleanup, 10000);
  const [email, setEmail] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [message, setMessage] = useState('');
  const [removing, setRemoving] = useState(null);
  const [expanded, setExpanded] = useState(null);

  async function add(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setMessage('');
    try {
      const student = await api.addStudent(email);
      setEmail('');
      setMessage(student.name + ' now has access.');
      progress.reload();
    } catch (problem) {
      setError(problem);
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    setBusy(true);
    setError(null);
    setMessage('');
    try {
      const result = await api.removeStudent(removing.studentId);
      setMessage(removing.name + ' was removed.' + (result.cleanupPending ? ' Lab cleanup is pending.' : ''));
      setExpanded(null);
      setRemoving(null);
      progress.reload();
      cleanup.reload();
    } catch (problem) {
      setError(problem);
    } finally {
      setBusy(false);
    }
  }

  return <section className="panel admin-panel">
    <h2>Student Management</h2>
    <form className="portal-form add-student" onSubmit={add}>
      <label>Student email<input type="email" required maxLength={254} value={email}
        onChange={event => setEmail(event.target.value)} /></label>
      <button className="button compact" disabled={busy}>Add Student</button>
    </form>
    {!removing && <ErrorMessage error={error} />}
    {message && <p className="notice good" role="status">{message}</p>}
    {cleanup.data?.pending > 0 && <p className="notice" role="status">
      Lab cleanup is pending for {cleanup.data.pending} removed {cleanup.data.pending === 1 ? 'student' : 'students'}.
    </p>}
    <Resource resource={progress} label="student progress">{students => students.length ? <ul className="stack">
      {students.map(student => <li className="student-row" key={student.studentId}>
        <div className="split"><div><strong>{student.name}</strong><small className="student-email muted">{student.email}</small></div>
          <span>{percent(student.completed, student.total)}%</span></div>
        <ProgressBar value={percent(student.completed, student.total)} label={'Progress for ' + student.name} />
        <small className="muted">{student.completed} of {student.total} completed · {student.inProgress} in progress</small>
        <div className="actions student-actions">
          <button className="button secondary compact" aria-expanded={expanded === student.studentId}
            onClick={() => setExpanded(expanded === student.studentId ? null : student.studentId)}>View Progress</button>
          <button className="button secondary compact" disabled={busy}
            onClick={() => { setError(null); setRemoving(student); }}>Remove Student</button>
        </div>
        {expanded === student.studentId && (student.attempts.length ? <ul className="student-history">
          {student.attempts.map(attempt => <li key={attempt.id}>
            <strong>{attempt.assignment.title}</strong>
            <small className="muted">{attempt.completedAt ? 'Completed' : 'In progress'}
              {attempt.score !== null ? ` · Score ${attempt.score} / ${attempt.maxScore}` : ''}</small>
          </li>)}
        </ul> : <p className="muted">No assignment attempts yet.</p>)}
      </li>)}
    </ul> : <p className="muted">No students have joined this workspace yet.</p>}</Resource>
    {removing && <dialog className="editor" aria-labelledby="remove-student-title"
      ref={element => { if (element && !element.open) element.showModal(); }}
      onCancel={event => { event.preventDefault(); if (!busy) setRemoving(null); }}>
      <h2 id="remove-student-title">Remove {removing.name}?</h2>
      <p>They will lose access to this learning space. Their history will be available again if you re-add them.</p>
      <ErrorMessage error={error} />
      <div className="actions student-actions">
        <button className="button secondary compact" disabled={busy} onClick={() => setRemoving(null)}>Cancel</button>
        <button className="button compact" disabled={busy} onClick={remove}>{busy ? 'Removing…' : 'Confirm Removal'}</button>
      </div>
    </dialog>}
  </section>;
}
