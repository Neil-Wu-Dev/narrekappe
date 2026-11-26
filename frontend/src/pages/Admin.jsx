import { useState } from 'react';
import { api } from '../api/client';
import { useResource } from '../hooks/useResource';
import { Connection, display, ErrorMessage, percent, ProgressBar, Resource } from '../components/Common';
import { LabControls } from './Student';

const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function AdminDashboard() {
  const catalog = useResource(api.adminAssignments);
  const progress = useResource(api.groupProgress);
  const monitoring = useResource(api.monitoring, 10000);
  const alerts = useResource(api.alerts, 10000);
  const [editor, setEditor] = useState(null);
  const [lab, setLab] = useState(null);
  const [feedback, setFeedback] = useState('');

  function saved(message) {
    setEditor(null);
    setFeedback(message);
    catalog.reload();
    progress.reload();
  }

  return <main className="shell">
    <div className="page-heading">
      <div><h1>Admin Dashboard</h1><p className="muted">Manage assignments, review learning progress and monitor the training environment.</p></div>
      <button className="button" onClick={() => { setFeedback(''); setEditor('new'); }}>+ Create Assignment</button>
    </div>
    <section aria-label="Overview" className="panel admin-overview">
      <Overview label="Student sessions" resource={progress} value={data => data.length} />
      <Overview label="Assignments" resource={catalog} value={data => data.length} />
      <Overview label="Occupied lab slots" resource={monitoring} value={data => `${data.slots.used} / ${data.slots.total}`} />
    </section>
    <div className="admin-grid">
      <section className="panel admin-panel">
        <h2>Assignment Management</h2>
        {feedback && <p className="notice good" role="status">{feedback}</p>}
        <Resource resource={catalog} label="assignments">{items => items.length ? <ul className="stack">
          {items.map(({ id, content, ...rest }) => <li className="list-row" key={id}>
            <div><strong>{content.title}</strong><small className="capitalize">{content.topic} · {display(content.type)} · {content.published ? 'Published' : 'Unpublished'}</small></div>
            <button className="button compact secondary" onClick={() => { setFeedback(''); setEditor({ id, content, ...rest }); }}>Manage</button>
          </li>)}
        </ul> : <p className="muted">Create an assignment to begin building your catalog.</p>}</Resource>
      </section>
      <section className="panel admin-panel">
        <h2>Student Progress</h2>
        <Resource resource={progress} label="student progress">{students => students.length ? <ul className="stack">
          {students.map(student => <li className="student-row" key={student.studentId}>
            <div className="split"><strong title={student.studentId}>Student {student.studentId.slice(0, 8)}</strong><span>{percent(student.completed, student.total)}%</span></div>
            <ProgressBar value={percent(student.completed, student.total)} label={`Progress for ${student.studentId}`} />
            <small className="muted">{student.completed} of {student.total} completed · {student.inProgress} in progress</small>
          </li>)}
        </ul> : <p className="muted">No student sessions yet.</p>}</Resource>
      </section>
      <section className="panel admin-panel">
        <div className="split"><h2>Monitoring</h2><Connection resource={monitoring} /></div>
        <Resource resource={monitoring} label="environment metrics">{data => <>
          <p className="muted">{data.slots.total} total slots · {data.slots.used} occupied · {data.slots.free} free</p>
          <div className="server-metrics">
            {[['CPU', 'cpu', 'yellow'], ['Memory', 'ram', 'cyan'], ['Storage', 'storage', 'pink']].map(([name, key, color]) =>
              <div key={key}><div className="split"><span>{name}</span><strong>{data.server[key]}%</strong></div>
                <ProgressBar value={data.server[key]} label={name + ' usage'} color={color} /></div>)}
          </div>
          <h3>Lab / Machine Management</h3>
          {data.labs.length ? <ul className="stack">{data.labs.map(item =>
            <li className="list-row" key={item.attemptId}>
              <div><strong>{item.slotId}</strong> <span className="capitalize">{display(item.labStatus)}</span>
                <small>Student VM {display(item.studentVM.status)} · CPU {item.studentVM.cpu}%</small>
                <small>Target VM {display(item.targetVM.status)}</small></div>
              {uuid.test(item.attemptId) && <button className="button compact secondary" onClick={() => setLab(item.attemptId)}>Open Lab Controls</button>}
            </li>)}</ul> : <p className="muted">No labs reported.</p>}
        </>}</Resource>
        {lab && <div className="lab-panel inset">
          <button className="text-button" onClick={() => setLab(null)}>Close lab controls</button>
          <LabControls key={lab} id={lab} admin onUpdate={monitoring.reload} />
        </div>}
      </section>
      <section className="panel admin-panel">
        <div className="split"><h2>Infrastructure Alerts</h2><Connection resource={alerts} /></div>
        <Resource resource={alerts} label="infrastructure alerts">{data => data.alerts.length ? <ul className="stack">
          {data.alerts.map(alert => <li className="alert-row" key={alert.alertId}>
            <strong>{alert.message}</strong><small>{[display(alert.type), alert.source, alert.slotId, alert.attemptId].filter(Boolean).join(' · ')}</small>
          </li>)}
        </ul> : <p className="muted">No alerts reported.</p>}</Resource>
      </section>
    </div>
    {editor && <AssignmentEditor key={editor.id || 'new'} assignment={editor === 'new' ? null : editor}
      onCancel={() => setEditor(null)} onSaved={saved} />}
  </main>;
}

function Overview({ label, resource, value }) {
  return <div><span>{label}</span><strong>{resource.data ? value(resource.data) : '—'}</strong>
    {resource.error && <small className="muted">Unavailable</small>}</div>;
}

function newAssignment() {
  return { title: '', topic: '', description: '', material: '', type: 'THEORY',
    difficulty: 'EASY', estimatedMinutes: '', templateId: '', published: false, questions: [] };
}

function newQuestion() {
  return { id: globalThis.crypto.randomUUID(), type: 'MULTIPLE_CHOICE', prompt: '',
    options: ['', ''], correctAnswer: '', points: 1, correctOption: '' };
}

function AssignmentEditor({ assignment, onCancel, onSaved }) {
  const [draft, setDraft] = useState(() => {
    const content = assignment?.content ?? newAssignment();
    return { ...content, questions: content.questions.map(question => ({
      ...question, correctOption: question.options.indexOf(question.correctAnswer),
    })) };
  });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [confirmArchive, setConfirmArchive] = useState(false);
  const practical = draft.type === 'PRACTICAL';

  function change(field, value) {
    setDraft(current => ({ ...current, [field]: value }));
  }

  function updateQuestion(index, fields) {
    setDraft(current => ({ ...current,
      questions: current.questions.map((question, i) => i === index ? { ...question, ...fields } : question),
    }));
  }

  async function save(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const body = { ...draft, estimatedMinutes: Number(draft.estimatedMinutes),
        templateId: practical ? draft.templateId : null,
        questions: practical ? [] : draft.questions.map(({ correctOption, ...question }) => ({
          ...question, points: Number(question.points),
          correctAnswer: question.type === 'MULTIPLE_CHOICE' ? question.options[correctOption] : question.correctAnswer,
        })),
      };
      if (assignment) await api.editAssignment(assignment.id, assignment.revisionId, body);
      else await api.createAssignment(body);
      onSaved(assignment ? 'Assignment changes saved.' : 'Assignment created.');
    } catch (error) {
      setError(error);
    } finally {
      setBusy(false);
    }
  }

  async function archive() {
    setBusy(true);
    setError(null);
    try {
      await api.archiveAssignment(assignment.id, assignment.revisionId);
      onSaved('Assignment unpublished.');
    } catch (error) {
      setError(error);
    } finally {
      setBusy(false);
    }
  }

  return <dialog ref={element => { if (element && !element.open) element.showModal(); }} className="editor"
    aria-labelledby="editor-title" onCancel={event => { event.preventDefault(); if (!busy) onCancel(); }}>
    <div className="split editor-header">
      <h2 id="editor-title">{assignment ? 'Edit Assignment' : 'Create Assignment'}</h2>
      <button type="button" className="button secondary compact" disabled={busy} onClick={onCancel}>Close</button>
    </div>
    <form onSubmit={save}>
      <fieldset disabled={busy} className="form-fields">
        <div className="form-grid">
          <label>Title<input required maxLength={160} value={draft.title} onChange={event => change('title', event.target.value)} /></label>
          <label>Topic<input required maxLength={80} value={draft.topic} onChange={event => change('topic', event.target.value)} /></label>
          <label>Assignment type<select value={draft.type} onChange={event => change('type', event.target.value)}>
            <option value="THEORY">Theoretical</option><option value="PRACTICAL">Practical</option></select></label>
          <label>Difficulty<select value={draft.difficulty} onChange={event => change('difficulty', event.target.value)}>
            <option value="EASY">Easy</option><option value="MEDIUM">Medium</option><option value="HARD">Hard</option></select></label>
          <label>Estimated minutes<input required type="number" min={6} max={1440} value={draft.estimatedMinutes} onChange={event => change('estimatedMinutes', event.target.value)} /></label>
          {practical && <label>Orchestrator template ID<input required={draft.published} maxLength={160}
            value={draft.templateId || ''} onChange={event => change('templateId', event.target.value)} /></label>}
        </div>
        <label>Mission<textarea required rows={3} maxLength={8000} value={draft.description} onChange={event => change('description', event.target.value)} /></label>
        <label>Learning material<textarea rows={4} maxLength={32000} value={draft.material} onChange={event => change('material', event.target.value)} /></label>
        {!practical && <section className="edit-questions">
          <div className="split"><h3>Theory Questions</h3>
            <button className="button compact" type="button" disabled={draft.questions.length >= 100}
              onClick={() => change('questions', [...draft.questions, newQuestion()])}>+ Add Question</button></div>
          {!draft.questions.length && <p className="muted">Add at least one question to publish a theory assignment.</p>}
          {draft.questions.map((question, index) => <QuestionEditor key={question.id} question={question} number={index + 1}
            change={fields => updateQuestion(index, fields)}
            remove={() => change('questions', draft.questions.filter((_, i) => i !== index))} />)}
        </section>}
        <label className="choice"><input type="checkbox" checked={draft.published} onChange={event => change('published', event.target.checked)} />Publish to student catalog</label>
      </fieldset>
      <ErrorMessage error={error} />
      <div className="actions">
        <button className="button" disabled={busy}>{busy ? 'Saving…' : 'Save Assignment'}</button>
        {assignment?.content.published && <button type="button" className="button secondary" disabled={busy}
          onClick={() => setConfirmArchive(value => !value)}>Unpublish</button>}
      </div>
      {confirmArchive && <div className="notice archive-prompt">
        <p>Remove this assignment from the student catalog? Existing attempts will remain available.</p>
        <button className="button secondary compact" type="button" disabled={busy} onClick={archive}>Confirm Unpublish</button>
      </div>}
    </form>
  </dialog>;
}

function QuestionEditor({ question, number, change, remove }) {
  const choice = question.type === 'MULTIPLE_CHOICE';

  function deleteOption(index) {
    const correct = Number(question.correctOption);
    change({ options: question.options.filter((_, i) => i !== index),
      correctOption: question.correctOption === '' || correct === index ? '' : correct > index ? correct - 1 : correct });
  }

  return <fieldset className="inset question-edit">
    <legend>Question {number}</legend>
    <div className="form-grid">
      <label>Question type<select value={question.type} onChange={event => change({ type: event.target.value,
        options: event.target.value === 'MULTIPLE_CHOICE' ? ['', ''] : [], correctOption: '', correctAnswer: '' })}>
        <option value="MULTIPLE_CHOICE">Multiple choice</option><option value="SHORT_ANSWER">Short answer</option>
      </select></label>
      <label>Points<input type="number" min={1} max={1000} required value={question.points} onChange={event => change({ points: event.target.value })} /></label>
    </div>
    <label>Prompt<textarea required rows={2} maxLength={4000} value={question.prompt} onChange={event => change({ prompt: event.target.value })} /></label>
    {choice ? <>
      {question.options.map((option, i) => <div className="option-row" key={i}>
        <label>Option {i + 1}<input required maxLength={500} value={option}
          onChange={event => change({ options: question.options.map((value, index) => index === i ? event.target.value : value) })} /></label>
        <button className="button secondary compact" type="button" aria-label={`Remove option ${i + 1}`}
          disabled={question.options.length <= 2} onClick={() => deleteOption(i)}>Remove</button>
      </div>)}
      <div className="actions"><button type="button" className="button secondary compact" disabled={question.options.length >= 20}
        onClick={() => change({ options: [...question.options, ''] })}>+ Add Option</button></div>
      <label>Correct option<select required value={question.correctOption} onChange={event => change({ correctOption: event.target.value })}>
        <option value="">Select an option</option>
        {question.options.map((option, i) => <option key={i} value={i}>Option {i + 1}{option.trim() ? ` · ${option}` : ''}</option>)}
      </select></label>
    </> : <label>Correct answer<input required maxLength={4000} value={question.correctAnswer}
      onChange={event => change({ correctAnswer: event.target.value })} /><small className="muted">Matching is case-sensitive.</small></label>}
    <button type="button" className="text-button danger-link" onClick={remove}>Remove Question</button>
  </fieldset>;
}

