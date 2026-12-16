import { useState } from 'react';
import { ErrorMessage, Resource } from '../components/Common';
import { LearningProgress } from '../components/LearningProgress';
import { useResource } from '../hooks/useResource';

const selectionLimit = 100;

export function StudentManagementPage({ api, path }) {
  const progress = useResource(api.groupProgress);
  const catalog = useResource(api.publishedAssignments);
  const cleanup = useResource(api.cleanup, 10000);
  const [query, setQuery] = useState('');
  const [email, setEmail] = useState('');
  const [selected, setSelected] = useState(new Set());
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [message, setMessage] = useState('');
  const [removing, setRemoving] = useState(false);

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
      const result = await api.removeStudents([...selected]);
      setMessage(`${result.removed} ${result.removed === 1 ? 'student was' : 'students were'} removed.`);
      setSelected(new Set());
      setRemoving(false);
      progress.reload();
      cleanup.reload();
    } catch (problem) {
      setError(problem);
    } finally {
      setBusy(false);
    }
  }

  function toggle(id) {
    setSelected(current => {
      const next = new Set(current);
      if (next.has(id)) next.delete(id);
      else if (next.size < selectionLimit) next.add(id);
      return next;
    });
  }

  function closeRemoval() {
    setRemoving(false);
    setError(null);
  }

  return <main className="shell">
    <a className="back" href={'#' + path}>← Back to workspace</a>
    <div className="page-heading management-heading"><h1>Student Management</h1></div>
    <section className="panel admin-panel management-list">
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
      <Resource resource={catalog} label="published assignments">{assignments =>
        <Resource resource={progress} label="student progress">{students => {
          const search = query.trim().toLowerCase();
          const shown = students.filter(student => [student.name, student.email].some(value => value.toLowerCase().includes(search)));
          return <>
            <div className="students-toolbar">
              <label>Find a student<input type="search" placeholder="Search by name or email" value={query}
                onChange={event => setQuery(event.target.value)} /></label>
              <div className="actions">
                <button className="button secondary compact" disabled={!shown.length || selected.size >= selectionLimit}
                  onClick={() => setSelected(current => new Set([...current, ...shown.map(student => student.studentId)].slice(0, selectionLimit)))}>
                  Select Results
                </button>
                <button className="button secondary compact" disabled={!selected.size} onClick={() => setSelected(new Set())}>Clear</button>
                <button className="button compact" disabled={!selected.size || busy}
                  onClick={() => { setError(null); setRemoving(true); }}>Remove Selected ({selected.size})</button>
              </div>
            </div>
            {selected.size === selectionLimit && <p className="muted" role="status">Up to {selectionLimit} students can be removed at once.</p>}
            {shown.length ? <ul className="stack student-cards">
              {shown.map(student => <li className="student-row" key={student.studentId}>
                <label className="student-identity">
                  <input type="checkbox" checked={selected.has(student.studentId)}
                    disabled={busy || (selected.size >= selectionLimit && !selected.has(student.studentId))}
                    onChange={() => toggle(student.studentId)} />
                  <span><strong>{student.name}</strong><small className="student-email muted">{student.email}</small></span>
                </label>
                <LearningProgress progress={student} catalog={assignments} name={student.name}
                  reviewPath={id => '#' + path + '/students/attempts/' + id} />
              </li>)}
            </ul> : <p className="muted">{students.length ? 'No students match this search.' : 'No students have joined this workspace yet.'}</p>}
          </>;
        }}</Resource>}
      </Resource>
    </section>
    {removing && <dialog className="editor confirm-dialog" aria-labelledby="remove-students-title"
      ref={element => { if (element && !element.open) element.showModal(); }}
      onCancel={event => { event.preventDefault(); if (!busy) closeRemoval(); }}>
      <h2 id="remove-students-title">Remove {selected.size} {selected.size === 1 ? 'student' : 'students'}?</h2>
      <p className="muted">Selected students will lose access to this workspace. Their history will return if they are re-added.</p>
      <ErrorMessage error={error} />
      <div className="actions">
        <button className="button secondary compact" disabled={busy} onClick={closeRemoval}>Cancel</button>
        <button className="button compact" disabled={busy} onClick={remove}>{busy ? 'Removing…' : 'Confirm Removal'}</button>
      </div>
    </dialog>}
  </main>;
}
