import { useState } from 'react';
import { ErrorMessage } from './Common';

export function WorkspaceName({ workspace, api, onUpdated, onDeleted }) {
  const [name, setName] = useState(workspace.name);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [saved, setSaved] = useState('');
  const [deleting, setDeleting] = useState(false);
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

  async function remove() {
    setBusy(true);
    setError(null);
    try {
      await api.deleteWorkspace();
      onDeleted();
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
      {!deleting && <ErrorMessage error={error} />}
      {saved && <p role="status" className="notice good">{saved}</p>}
      <button className="button compact" disabled={busy}>{busy ? 'Saving…' : 'Save Workspace Name'}</button>
    </form>
    <button className="text-button danger-link workspace-delete" onClick={() => { setError(null); setDeleting(true); }}>
      Delete Workspace
    </button>
    {deleting && <dialog className="editor confirm-dialog" aria-labelledby="delete-workspace-title"
      ref={element => { if (element && !element.open) element.showModal(); }}
      onCancel={event => { event.preventDefault(); if (!busy) { setDeleting(false); setError(null); } }}>
      <h2 id="delete-workspace-title">Delete {workspace.name}?</h2>
      <p className="muted">Students will lose access. The workspace and its learning history will be retained in storage.</p>
      <ErrorMessage error={error} />
      <div className="actions">
        <button className="button secondary compact" disabled={busy} onClick={() => { setDeleting(false); setError(null); }}>Cancel</button>
        <button className="button compact" disabled={busy} onClick={remove}>{busy ? 'Deleting…' : 'Delete Workspace'}</button>
      </div>
    </dialog>}
  </details>;
}

export function NewWorkspace({ api, onCreated, onClose }) {
  const [name, setName] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function create(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      onCreated(await api.createWorkspace(name));
    } catch (problem) {
      setError(problem);
    } finally {
      setBusy(false);
    }
  }

  return <dialog className="editor confirm-dialog" aria-labelledby="create-workspace-title"
    ref={element => { if (element && !element.open) element.showModal(); }}
    onCancel={event => { event.preventDefault(); if (!busy) onClose(); }}>
    <h2 id="create-workspace-title">Create Workspace</h2>
    <form className="portal-form" onSubmit={create}>
      <label>Workspace name<input autoFocus required maxLength={100} value={name} onChange={event => setName(event.target.value)} /></label>
      <ErrorMessage error={error} />
      <div className="actions">
        <button type="button" className="button secondary compact" disabled={busy} onClick={onClose}>Cancel</button>
        <button className="button compact" disabled={busy}>{busy ? 'Creating…' : 'Create Workspace'}</button>
      </div>
    </form>
  </dialog>;
}
