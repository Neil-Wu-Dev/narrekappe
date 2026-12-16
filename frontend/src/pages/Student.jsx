import { useCallback, useMemo, useState } from 'react';
import { useResource } from '../hooks/useResource';
import { Connection, display, ErrorMessage, Resource } from '../components/Common';
import { LearningProgress } from '../components/LearningProgress';

export function StudentDashboard({ api, spacePath }) {
  const dashboard = useResource(api.progress);
  return <main className="shell">
    <h1>Student Dashboard</h1>
    <Resource resource={dashboard} label="your progress">{data => <Catalog progress={data} api={api} spacePath={spacePath} />}</Resource>
  </main>;
}

function Catalog({ progress, api, spacePath }) {
  const assignments = progress.catalog;
  const [filters, setFilters] = useState({ type: '', topic: '', difficulty: '' });
  const [error, setError] = useState(null);
  const [pending, setPending] = useState(null);
  const topics = useMemo(() => [...new Set([
    ...assignments.map(item => item.topic), ...progress.attempts.map(item => item.assignment.topic),
  ])].sort(), [assignments, progress]);
  const byAssignment = new Map(progress.attempts.map(attempt => [attempt.assignment.id, attempt]));
  const items = Array.from(new Map([...assignments, ...progress.attempts
    .filter(attempt => !assignments.some(item => item.id === attempt.assignment.id))
    .map(attempt => attempt.assignment)].map(item => [item.id, item])).values());
  const shown = items.filter(item => Object.entries(filters).every(([field, value]) => !value || item[field] === value))
    .sort((a, b) => Number(Boolean(byAssignment.get(a.id)?.completedAt)) - Number(Boolean(byAssignment.get(b.id)?.completedAt)));

  async function open(id) {
    setPending(id);
    setError(null);
    try {
      const existing = byAssignment.get(id);
      const attemptId = existing ? existing.id : (await api.startAttempt(id)).attempt.id;
      if (window.location.hash === '#' + spacePath) {
        window.location.hash = spacePath + '/attempts/' + attemptId;
      }
    } catch (error) {
      setError(error);
    } finally {
      setPending(null);
    }
  }

  return <>
    <section className="progress-card panel" aria-label="Your learning progress">
      <div className="progress-counts">
        <div><span>In progress</span><strong>{progress.inProgress}</strong></div>
        <div><span>Completed</span><strong>{progress.completed}</strong></div>
      </div>
      <LearningProgress progress={progress} catalog={assignments}
        reviewPath={id => '#' + spacePath + '/attempts/' + id} />
    </section>
    <h2 className="section-title">Explore Assignments</h2>
    <div className="filters">
      <Filter label="Assignment type" value={filters.type} options={[['', 'All'], ['THEORY', 'Theoretical'], ['PRACTICAL', 'Practical']]}
        primary onChange={type => setFilters({ ...filters, type })} />
      <Filter label="Assignment topic" value={filters.topic} options={[['', 'All'], ...topics.map(topic => [topic, topic])]}
        onChange={topic => setFilters({ ...filters, topic })} />
      <Filter label="Difficulty level" value={filters.difficulty} options={[['', 'All'], ['EASY', 'Easy'], ['MEDIUM', 'Medium'], ['HARD', 'Hard']]}
        onChange={difficulty => setFilters({ ...filters, difficulty })} />
    </div>
    <ErrorMessage error={error} />
    {shown.length ? <div className="assignment-grid">
      {shown.map(item => {
        const attempt = byAssignment.get(item.id);
        return <article key={item.id} className="assignment-card">
          <div className="card-top"><span>{item.topic}</span><span className="capitalize">{display(item.difficulty)} · {display(item.type)}</span></div>
          <div className="card-content">
            <div className="card-meta"><span>{item.estimatedMinutes} min</span><span>{attempt?.completedAt ? 'Completed' : attempt ? 'In progress' : 'Not started'}</span></div>
            <h3>{item.title}</h3>
            <p>{item.description}</p>
            <button className={`button ${attempt?.completedAt ? 'secondary' : ''}`} disabled={pending !== null} onClick={() => open(item.id)}>
              {pending === item.id ? 'Opening…' : attempt?.completedAt ? 'Review Assignment' : attempt ? 'Continue Assignment' : 'Start Assignment'}
            </button>
          </div>
        </article>;
      })}
    </div> : <p className="notice">{items.length ? 'No assignments match these filters.' : 'No assignments have been published yet.'}</p>}
  </>;
}

function Filter({ label, value, options, onChange, primary }) {
  return <div className="filter-row" role="group" aria-label={label}>
    <span>{label}</span>
    <div className={`segmented ${primary ? 'primary' : ''}`}>
      {options.map(([id, name]) => <button key={id} type="button" aria-pressed={id === value} onClick={() => onChange(id)}>{name}</button>)}
    </div>
  </div>;
}

export function AttemptPage({ id, api, spacePath, admin = false }) {
  const load = useCallback(signal => admin ? api.reviewAttempt(id, signal) : api.attempt(id, signal), [api, id, admin]);
  const attempt = useResource(load);
  return <main className="shell detail">
    <a className="back" href={'#' + spacePath + (admin ? '/students' : '')}>← Back to {admin ? 'Student Management' : 'dashboard'}</a>
    <Resource resource={attempt} label="assignment">{data => <AssignmentDetail initial={data} api={api} admin={admin} />}</Resource>
  </main>;
}

function AssignmentDetail({ initial, api, admin }) {
  const [data, setData] = useState(initial);
  const [answers, setAnswers] = useState(initial.answers);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const { attempt, assignment } = data;
  const meta = assignment.summary;
  const finished = Boolean(attempt.completedAt);
  const practical = meta.type === 'PRACTICAL';
  const results = new Map(data.results.map(result => [result.questionId, result]));

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      setData(await api.submit(attempt.id, practical ? {} : answers, practical));
    } catch (error) {
      setError(error);
    } finally {
      setBusy(false);
    }
  }

  return <>
    <header className="detail-header">
      <p className="section-title">Assignment</p>
      <h1>{meta.title}</h1>
      <p className="muted capitalize">{meta.topic} · {display(meta.difficulty)} · {meta.estimatedMinutes} min</p>
    </header>
    <section><h2>Your Mission</h2><p className="preserve">{meta.description}</p></section>
    {assignment.material && <section><h2>Learning Material</h2><p className="preserve">{assignment.material}</p></section>}
    {practical
      ? <PracticalAttempt api={api} id={attempt.id} finished={finished} busy={busy} error={error} onSubmit={submit} />
      : <form className="assignment-form" onSubmit={submit}>
        <h2>{finished ? admin ? 'Submitted Answers' : 'Your Answers' : 'Complete the Questions'}</h2>
        {assignment.questions.map((question, index) => {
          const result = results.get(question.id);
          return <fieldset key={question.id} className={`panel question ${result && !result.correct ? 'question-incorrect' : ''}`} disabled={finished || busy}>
          <legend>{index + 1}. {question.prompt} <span className="muted">({question.points} {question.points === 1 ? 'point' : 'points'})</span></legend>
          {question.type === 'MULTIPLE_CHOICE' ? question.options.map(option => <label className="choice" key={option}>
            <input type="radio" name={question.id} value={option} checked={answers[question.id] === option} required
              onChange={() => setAnswers({ ...answers, [question.id]: option })} />{option}
          </label>) : <textarea aria-label={question.prompt} rows={3} maxLength={4000} required
            value={answers[question.id] || ''} onChange={event => setAnswers({ ...answers, [question.id]: event.target.value })} />}
          {result && <div className="answer-feedback">
            <strong>{result.correct ? 'Correct' : 'Incorrect'} · {result.earnedPoints} / {question.points} points</strong>
            {!result.correct && <p className="preserve">Correct answer · {result.correctAnswer}</p>}
          </div>}
        </fieldset>;
        })}
        <ErrorMessage error={error} />
        {finished ? <p className="notice good" role="status">Completed · Score {attempt.score} / {attempt.maxScore}
          {' · '}{data.incorrectCount} of {assignment.questions.length} questions incorrect</p>
          : <button className="button" disabled={busy}>{busy ? 'Submitting…' : 'Submit Answers'}</button>}
      </form>}
  </>;
}



export function LabControls({ api, id, admin = false, onUpdate, children }) {
  const load = useCallback(signal => api.lab(id, signal), [api, id]);
  const resource = useResource(load, 3000);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const lab = resource.data;

  async function act(action) {
    setBusy(true);
    setError(null);
    try {
      await api.labAction(id, action);
      onUpdate?.();
    } catch (error) {
      setError(error);
    } finally {
      resource.reload(true);
      setBusy(false);
    }
  }

  return <>
    <div className="split"><h2>{admin ? 'Lab Controls' : 'Training Machine'}</h2><Connection resource={resource} /></div>
    <Resource resource={resource} label="lab status">{state => <>
      <dl className="lab-grid">
        <div><dt>Lab</dt><dd>{state.labStatus ? display(state.labStatus) : 'Not started'}</dd></div>
        <div><dt>Student VM</dt><dd>{state.studentVmStatus ? display(state.studentVmStatus) : '—'}</dd></div>
        <div><dt>Target VM</dt><dd>{state.targetVmStatus ? display(state.targetVmStatus) : '—'}</dd></div>
        <div><dt>Slot</dt><dd>{state.slotId || '—'}</dd></div>
      </dl>
      {state.pendingOperation && <p className="notice" role="status">Awaiting Orchestrator confirmation for {state.pendingOperation}.</p>}
      {state.labStatus === 'ready' && !state.connectUrl && !admin && <p className="notice">A connection link is unavailable. Check both VM statuses.</p>}
      <div className="actions">
        {!admin && state.canStart && <button className="button" disabled={busy} onClick={() => act('start')}>Start Lab</button>}
        {!admin && state.connectUrl && !busy && <a className="button" href={state.connectUrl} target="_blank" rel="noreferrer">Connect to Lab</a>}
        {state.canStop && <button className="button secondary" disabled={busy} onClick={() => act('stop')}>Stop Lab</button>}
        {state.canReset && <button className="button secondary" disabled={busy} onClick={() => act('reset')}>Reset Target VM</button>}
      </div>
    </>}</Resource>
    <ErrorMessage error={error} />
    {children?.(lab, busy)}
  </>;
}

function PracticalAttempt({ api, id, finished, busy, error, onSubmit }) {
  if (finished) return <p className="notice good" role="status">Completed · Manually recorded</p>;
  return <section className="panel lab-panel">
    <LabControls api={api} id={id}>{(lab, labBusy) => <form onSubmit={onSubmit} className="manual-form">
      <h2>Record Completion</h2>
      <p className="muted">Stop the lab first. Practical completion is recorded manually.</p>
      <ErrorMessage error={error} />
      <button className="button" disabled={lab?.labStatus !== 'stopped' || Boolean(lab.pendingOperation) || busy || labBusy}>{busy ? 'Saving…' : 'Mark Complete'}</button>
    </form>}</LabControls>
  </section>;
}

