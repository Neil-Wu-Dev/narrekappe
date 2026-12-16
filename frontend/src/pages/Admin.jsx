import { useState } from 'react';
import { WorkspaceName } from '../components/WorkspaceManagement';
import { useResource } from '../hooks/useResource';
import { Connection, display, ErrorMessage, Resource } from '../components/Common';
import { LabControls } from './Student';

const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function AdminDashboard({ api, workspace, path, onWorkspaceUpdated, onWorkspaceDeleted }) {
  const catalog = useResource(api.adminAssignments);
  const progress = useResource(api.groupProgress);
  const monitoring = useResource(api.monitoring, 10000);
  const alerts = useResource(api.alerts, 10000);
  const [lab, setLab] = useState(null);

  return <main className="shell">
    <div className="page-heading">
      <div><h1>{workspace.name}</h1><p className="muted">Manage your assignments, students and lab activity.</p></div>
    </div>
    <nav className="management-links" aria-label="Workspace management">
      <a className="button" href={'#' + path + '/assignments'}>Assignment Management</a>
      <a className="button" href={'#' + path + '/students'}>Student Management</a>
    </nav>
    <WorkspaceName api={api} workspace={workspace} onUpdated={onWorkspaceUpdated} onDeleted={onWorkspaceDeleted} />
    <section aria-label="Overview" className="panel admin-overview">
      <Overview label="Students" resource={progress} value={data => data.length} />
      <Overview label="Assignments" resource={catalog} value={data => data.length} />
      <Overview label="Active labs" resource={monitoring} value={data => data.labs.filter(lab => lab.labStatus !== 'stopped').length} />
    </section>
    <div className="admin-grid">
      <section className="panel admin-panel">
        <div className="split"><h2>Workspace Labs</h2><Connection resource={monitoring} /></div>
        <Resource resource={monitoring} label="environment metrics">{data => <>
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
          <LabControls key={lab} api={api} id={lab} admin onUpdate={monitoring.reload} />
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
  </main>;
}

export function AssignmentManagementPage({ api, path }) {
  const catalog = useResource(api.adminAssignments);
  const topics = useResource(api.topics);
  const [editor, setEditor] = useState(null);
  const [feedback, setFeedback] = useState('');
  const [topicName, setTopicName] = useState('');
  const [topicError, setTopicError] = useState(null);
  const [topicBusy, setTopicBusy] = useState(false);
  const [deleting, setDeleting] = useState(null);

  async function changeTopic(event) {
    event.preventDefault();
    setTopicBusy(true);
    setTopicError(null);
    try {
      if (deleting) {
        await api.deleteTopic(deleting);
        setDeleting(null);
      } else {
        await api.createTopic(topicName.trim());
        setTopicName('');
      }
      topics.reload();
    } catch (problem) {
      setTopicError(problem);
    } finally {
      setTopicBusy(false);
    }
  }

  return <main className="shell">
    <a className="back" href={'#' + path}>← Back to workspace</a>
    <div className="page-heading management-heading">
      <h1>Assignment Management</h1>
      <button className="button" disabled={!topics.data?.length} onClick={() => { setFeedback(''); setEditor('new'); }}>
        + Create Assignment
      </button>
    </div>
    <div className="management-grid">
      <section className="panel admin-panel management-list">
        <h2>Assignments</h2>
        {feedback && <p className="notice good" role="status">{feedback}</p>}
        <Resource resource={catalog} label="assignments">{items => items.length ? <ul className="stack">
          {items.map(item => <li className="list-row" key={item.id}>
            <div><strong>{item.content.title}</strong><small>{item.content.topic} · <span className="capitalize">{display(item.content.type)}</span>
              {' · '}{item.content.published ? 'Published' : 'Unpublished'}</small></div>
            <button className="button compact secondary" onClick={() => { setFeedback(''); setEditor(item); }} disabled={!topics.data}>Manage</button>
          </li>)}
        </ul> : <p className="muted">No assignments yet.</p>}</Resource>
      </section>
      <section className="panel admin-panel">
        <h2>Topics</h2>
        <form className="portal-form" onSubmit={changeTopic}>
          <label>New topic<input value={topicName} maxLength={20} required pattern="[A-Za-z0-9 &amp;\-]+"
            className="topic-input" onChange={event => setTopicName(event.target.value)} aria-describedby="topic-guidance" /></label>
          <small id="topic-guidance" className="muted">1–20 characters. Use letters, digits, spaces, &amp; or hyphens.</small>
          <button className="button compact" disabled={topicBusy || Boolean(deleting)}>Add Topic</button>
        </form>
        {!deleting && <ErrorMessage error={topicError} />}
        <Resource resource={topics} label="topics">{items => items.length ? <ul className="stack">
          {items.map(({ name }) => <li className="list-row" key={name}>
            <strong>{name}</strong>
            <button className="button secondary compact" aria-label={`Delete topic ${name}`} disabled={topicBusy}
              onClick={() => { setTopicError(null); setDeleting(name); }}>Delete</button>
          </li>)}
        </ul> : <p className="muted">Add a topic to start creating assignments.</p>}</Resource>
      </section>
    </div>
    {editor && <AssignmentEditor api={api} key={editor.id || 'new'} assignment={editor === 'new' ? null : editor} topics={topics.data}
      onCancel={() => setEditor(null)} onSaved={message => {
        setEditor(null);
        setFeedback(message);
        catalog.reload();
      }} />}
    {deleting && <dialog className="editor confirm-dialog" aria-labelledby="delete-topic-title"
      ref={element => { if (element && !element.open) element.showModal(); }}
      onCancel={event => { event.preventDefault(); if (!topicBusy) { setDeleting(null); setTopicError(null); } }}>
      <h2 id="delete-topic-title">Delete {deleting}?</h2>
      <p className="muted">Only topics with no assignments using them can be deleted.</p>
      <ErrorMessage error={topicError} />
      <form className="actions" onSubmit={changeTopic}>
        <button type="button" className="button secondary compact" disabled={topicBusy}
          onClick={() => { setDeleting(null); setTopicError(null); }}>Cancel</button>
        <button className="button compact" disabled={topicBusy}>{topicBusy ? 'Deleting…' : 'Delete Topic'}</button>
      </form>
    </dialog>}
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

function AssignmentEditor({ api, assignment, topics, onCancel, onSaved }) {
  const [draft, setDraft] = useState(() => {
    const content = assignment?.content ?? newAssignment();
    return { ...content, questions: content.questions.map(question => ({
      ...question, correctOption: question.options.indexOf(question.correctAnswer),
    })) };
  });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [confirmation, setConfirmation] = useState(null);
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

  async function applyRemoval() {
    setBusy(true);
    setError(null);
    try {
      const deleting = confirmation === 'delete';
      const action = deleting ? api.deleteAssignment : api.archiveAssignment;
      await action(assignment.id, assignment.revisionId);
      onSaved(deleting ? 'Assignment deleted. Student history was kept.' : 'Assignment unpublished.');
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
          <label>Topic<select className="topic-select" required value={draft.topic} onChange={event => change('topic', event.target.value)}>
            <option value="" disabled>Select a topic</option>
            {topics.map(({ name }) => <option key={name} value={name}>{name}</option>)}
          </select></label>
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
          onClick={() => setConfirmation('archive')}>Unpublish</button>}
        {assignment && <button type="button" className="button secondary" disabled={busy}
          onClick={() => setConfirmation('delete')}>Delete Assignment</button>}
      </div>
      {confirmation && <div className="notice archive-prompt">
        <p>{confirmation === 'delete' ? 'Delete this assignment? Existing attempts will remain available.'
          : 'Unpublish this assignment? Existing attempts will remain available.'}</p>
        <div className="actions">
          <button className="button secondary compact" type="button" disabled={busy} onClick={() => setConfirmation(null)}>Cancel</button>
          <button className="button compact" type="button" disabled={busy} onClick={applyRemoval}>
            {confirmation === 'delete' ? 'Confirm Deletion' : 'Confirm Unpublish'}
          </button>
        </div>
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

