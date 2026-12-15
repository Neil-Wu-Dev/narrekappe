import { useState } from 'react';
import { api } from '../api/client';
import { ErrorMessage } from '../components/Common';

export function AccountEntry({ initialError, onLogin }) {
  const [registering, setRegistering] = useState(false);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState('STUDENT');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(initialError);
  const [message, setMessage] = useState('');

  function switchForm() {
    setRegistering(value => !value);
    setPassword('');
    setError(null);
    setMessage('');
  }

  async function submit(event) {
    event.preventDefault();
    setError(null);
    setMessage('');
    setBusy(true);
    try {
      if (registering) {
        const reply = await api.register({ name, email, password, role });
        setPassword('');
        setRegistering(false);
        setMessage(reply.message);
      } else {
        onLogin(await api.login({ email, password }));
      }
    } catch (problem) {
      setError(problem);
    } finally {
      setBusy(false);
    }
  }

  return <main className="welcome">
    <header className="welcome-hero">
      <div className="hero-inner">
        <p className="wordmark">Narrekappe Academy</p>
        <div className="welcome-copy">
          <h1>Empowering Next‑Gen Defenders</h1>
          <p>Build your cybersecurity skills through theory assignments and practical training.</p>
        </div>
      </div>
    </header>
    <section className="welcome-modes" aria-labelledby="account-title">
      <div className="welcome-modes-inner">
        <h2 id="account-title">{registering ? 'Create Your Account' : 'Sign In'}</h2>
        {message && <p className="notice good" role="status">{message}</p>}
        <form className="portal-form account-form" onSubmit={submit}>
          {registering && <label>Name<input required maxLength={100} autoComplete="name" value={name}
            onChange={event => setName(event.target.value)} /></label>}
          <label>Email<input required type="email" maxLength={254} autoComplete="username" value={email}
            onChange={event => setEmail(event.target.value)} /></label>
          <label>Password<input required type="password" minLength={registering ? 12 : undefined} maxLength={256}
            autoComplete={registering ? 'new-password' : 'current-password'} value={password}
            aria-describedby={registering ? 'password-help' : undefined} onChange={event => setPassword(event.target.value)} /></label>
          {registering && <>
            <small id="password-help" className="muted">Use 12 or more characters, including uppercase, lowercase, a number and a symbol.</small>
            <label>Account Type<select value={role} onChange={event => setRole(event.target.value)}>
              <option value="STUDENT">Student</option><option value="ADMIN">Administrator</option>
            </select></label>
          </>}
          <ErrorMessage error={error} />
          <button className="button" disabled={busy}>{busy ? 'Please wait…' : registering ? 'Create Account' : 'Sign In'}</button>
        </form>
        <button className="text-button account-switch" onClick={switchForm} disabled={busy}>
          {registering ? 'Back to sign in' : 'Create an account'}
        </button>
      </div>
    </section>
  </main>;
}
