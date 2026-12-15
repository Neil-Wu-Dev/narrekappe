import { StrictMode, useEffect, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { api, workspaceApi } from './api/client';
import { ErrorMessage, Resource } from './components/Common';
import { useResource } from './hooks/useResource';
import { AttemptPage, StudentDashboard } from './pages/Student';
import { AdminDashboard } from './pages/Admin';
import { AccountEntry } from './pages/Account';
import './styles.css';

const getRoute = () => window.location.hash.slice(1) || '/';
const spacePath = id => '/spaces/' + id;

function App() {
  const [actor, setActor] = useState(null);
  const [checking, setChecking] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    const controller = new AbortController();
    const expire = () => setActor(null);
    window.addEventListener('narrekappe:session-expired', expire);
    api.session(controller.signal).then(profile => {
      if (!controller.signal.aborted) setActor(profile);
    }).catch(problem => {
      if (!controller.signal.aborted && problem.status !== 401) setError(problem);
    }).finally(() => {
      if (!controller.signal.aborted) setChecking(false);
    });
    return () => {
      window.removeEventListener('narrekappe:session-expired', expire);
      controller.abort();
    };
  }, []);

  if (checking) return <main className="shell"><p role="status">Checking your session…</p></main>;
  if (!actor) return <AccountEntry initialError={error} onLogin={profile => {
    setError(null);
    setActor(profile);
  }} />;
  return <Portal key={actor.id} actor={actor} onProfile={setActor} onLogout={() => {
    setActor(null);
    window.location.hash = '/';
  }} />;
}

function Portal({ actor, onProfile, onLogout }) {
  const [route, setRoute] = useState(getRoute);
  const [profile, setProfile] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const spaces = useResource(api.workspaces, 15000);
  const admin = actor.role === 'ADMIN';
  const match = route.match(/^\/spaces\/([a-f0-9-]+)(?:\/attempts\/([a-f0-9-]+))?$/i);
  const available = spaces.data || [];
  const current = available.find(space => space.id === match?.[1]);
  const scopedApi = useMemo(() => current ? workspaceApi(current.id) : null, [current?.id]);

  useEffect(() => {
    const changed = () => setRoute(getRoute());
    window.addEventListener('hashchange', changed);
    window.addEventListener('focus', spaces.reload);
    return () => {
      window.removeEventListener('hashchange', changed);
      window.removeEventListener('focus', spaces.reload);
    };
  }, [spaces.reload]);

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [route]);

  useEffect(() => {
    if (current || !available.length) return;
    if (!match) window.location.hash = spacePath(available[0].id);
  }, [current, available, match]);

  async function logout() {
    setBusy(true);
    setError(null);
    try {
      await api.logout();
      onLogout();
    } catch (problem) {
      setError(problem);
      setBusy(false);
    }
  }

  return <>
    <header className="site-header">
      <div className="header-inner">
        <a className="wordmark" href="#/">Narrekappe Academy</a>
        <div className="header-actions">
          <span className="mode-tag">{admin ? 'Administrator' : 'Student'}</span>
          <button className="header-button" aria-expanded={profile} onClick={() => setProfile(value => !value)}>Profile</button>
          <button className="header-button" disabled={busy} onClick={logout}>{busy ? 'Signing out…' : 'Sign out'}</button>
        </div>
      </div>
    </header>
    {error && <div className="shell portal-notice"><ErrorMessage error={error} /></div>}
    {profile && <Profile actor={actor} onProfile={onProfile} onClose={() => setProfile(false)} />}
    <Resource resource={spaces} label={admin ? 'workspace' : 'learning spaces'}>{available => {
      if (!available.length) {
        return <main className="shell">
          <h1>{admin ? 'Workspace' : 'Learning Spaces'}</h1>
          <section className="panel portal-panel">
            <h2>{admin ? 'Workspace is unavailable' : 'Your learning spaces will appear here'}</h2>
            <p className="muted">{admin ? 'Refresh to try again.'
              : 'Share your registered email with an administrator so they can add you to their learning space.'}</p>
            <button className="button secondary compact" onClick={spaces.reload}>Refresh</button>
          </section>
        </main>;
      }

      return <>
        {!admin && <div className="portal-selector">
          <label>Learning Space
            <select value={current?.id || ''} onChange={event => { window.location.hash = spacePath(event.target.value); }}>
              {!current && <option value="" disabled>Select a learning space</option>}
              {available.map(space => <option key={space.id} value={space.id}>{space.name} · {space.ownerName}</option>)}
            </select>
          </label>
        </div>}
        {!current && match && <main className="shell"><p className="notice" role="status">
          This learning space is unavailable. {admin ? 'Open your workspace below.' : 'Choose a space you belong to.'}
        </p>{admin && <a className="button" href={'#' + spacePath(available[0].id)}>Open My Workspace</a>}</main>}
        {current && (admin
          ? <AdminDashboard key={current.id} api={scopedApi} workspace={current} onWorkspaceUpdated={spaces.reload} />
          : match?.[2]
            ? <AttemptPage key={current.id + match[2]} id={match[2]} api={scopedApi} spacePath={spacePath(current.id)} />
            : <StudentDashboard key={current.id} api={scopedApi} spacePath={spacePath(current.id)} />)}
      </>;
    }}</Resource>
  </>;
}

function Profile({ actor, onProfile, onClose }) {
  const [name, setName] = useState(actor.name);
  const [message, setMessage] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function save(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setMessage('');
    try {
      onProfile(await api.renameProfile(name));
      setMessage('Your profile has been updated.');
    } catch (problem) {
      setError(problem);
    } finally {
      setBusy(false);
    }
  }

  return <section className="shell portal-notice" aria-labelledby="profile-title">
    <div className="panel portal-panel">
      <div className="split"><h2 id="profile-title">Your Profile</h2>
        <button className="button secondary compact" onClick={onClose}>Close</button></div>
      <form className="portal-form" onSubmit={save}>
        <label>Name<input value={name} onChange={event => setName(event.target.value)} required maxLength={100} /></label>
        <label>Email<input value={actor.email} type="email" readOnly /></label>
        <ErrorMessage error={error} />
        {message && <p role="status" className="notice good">{message}</p>}
        <button className="button" disabled={busy}>{busy ? 'Saving…' : 'Save Name'}</button>
      </form>
    </div>
  </section>;
}

createRoot(document.getElementById('root')).render(<StrictMode><App /></StrictMode>);
