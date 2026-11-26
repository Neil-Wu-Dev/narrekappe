import { StrictMode, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { api } from './api/client';
import { ErrorMessage } from './components/Common';
import { AttemptPage, StudentDashboard } from './pages/Student';
import { AdminDashboard } from './pages/Admin';
import './styles.css';

function getRoute() {
  return window.location.hash.slice(1) || '/';
}

function App() {
  const [route, setRoute] = useState(getRoute);
  const [actor, setActor] = useState(null);
  const [checking, setChecking] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    const controller = new AbortController();
    function changeRoute() { setRoute(getRoute()); }
    window.addEventListener('hashchange', changeRoute);
    api.session(controller.signal).then(setActor).catch(error => {
      if (error.name !== 'AbortError' && error.status !== 401) setError(error);
    }).finally(() => {
      if (!controller.signal.aborted) setChecking(false);
    });
    return () => {
      window.removeEventListener('hashchange', changeRoute);
      controller.abort();
    };
  }, []);

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [route]);

  async function enter(mode) {
    setBusy(true);
    setError(null);
    try {
      setActor(await api.selectMode(mode));
      window.location.hash = mode === 'ADMIN' ? '/admin' : '/student';
    } catch (error) {
      setError(error);
    } finally {
      setBusy(false);
    }
  }

  const attempt = route.match(/^\/student\/attempts\/([a-f0-9-]+)$/i);
  const student = (route === '/student' || attempt) && actor?.mode === 'STUDENT';
  const admin = route === '/admin' && actor?.mode === 'ADMIN';
  if (!student && !admin) return <Welcome enter={enter} busy={busy || checking} error={error} />;

  return <>
    <header className="site-header">
      <div className="header-inner">
        <a className="wordmark" href="#/">Narrekappe Academy</a>
        <div className="header-actions"><span className="mode-tag">{admin ? 'Admin Mode' : 'Student Mode'}</span>
          <a className="switch-mode" href="#/">Switch Mode</a></div>
      </div>
    </header>
    {admin ? <AdminDashboard /> : attempt ? <AttemptPage id={attempt[1]} key={attempt[1]} /> : <StudentDashboard />}
  </>;
}

function Welcome({ enter, busy, error }) {
  return <main className="welcome">
    <header className="welcome-hero">
      <div className="hero-inner">
        <p className="wordmark">Narrekappe Academy</p>
        <h1>Empowering Next-Gen Defenders</h1>
        <p>Build your cybersecurity skills through theory assignments and practical training.</p>
      </div>
    </header>
    <section className="welcome-modes">
      <h2>Choose Your Mode</h2>
      <p className="muted">Open your student dashboard or manage the training environment as a guest.</p>
      <div className="mode-buttons">
        <button className="button" onClick={() => enter('STUDENT')} disabled={busy}>Student Mode <span aria-hidden="true">↗</span></button>
        <button className="button" onClick={() => enter('ADMIN')} disabled={busy}>Admin Mode <span aria-hidden="true">↗</span></button>
      </div>
      <ErrorMessage error={error} />
    </section>
  </main>;
}

createRoot(document.getElementById('root')).render(<StrictMode><App /></StrictMode>);

