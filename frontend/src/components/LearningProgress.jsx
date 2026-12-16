import { useId, useState } from 'react';
import { percent, ProgressBar } from './Common';

export function LearningProgress({ progress, catalog, reviewPath, name }) {
  const [open, setOpen] = useState(false);
  const titleId = useId();
  const completion = percent(progress.completed, progress.total);
  const graded = progress.possiblePoints > 0;
  const performance = percent(progress.earnedPoints, progress.possiblePoints);
  const attempts = new Map(progress.attempts.map(attempt => [attempt.assignment.id, attempt]));
  const entries = new Map(catalog.map(assignment => [assignment.id, assignment]));
  attempts.forEach(attempt => entries.set(attempt.assignment.id, attempt.assignment));

  return <div className="progress-metrics">
    <div>
      <div className="split"><strong>Completed Assignments</strong><strong>{completion}%</strong></div>
      <ProgressBar value={completion} label="Completed Assignments" />
      <small className="muted">{progress.completed} of {progress.total} completed · {progress.inProgress} in progress</small>
    </div>
    <div>
      <div className="split"><strong>Learning Performance</strong><strong>{graded ? performance + '%' : 'Ungraded'}</strong></div>
      <ProgressBar value={performance} label={graded ? 'Learning Performance' : 'Learning Performance: ungraded'} color="cyan" />
      <small className="muted">{graded ? `${progress.earnedPoints} of ${progress.possiblePoints} points across graded submissions`
        : 'No graded submissions yet'}</small>
    </div>
    <button className="button secondary compact" aria-haspopup="dialog" onClick={() => setOpen(true)}>View Assignment Grades</button>
    {open && <dialog className="editor grade-dialog" aria-labelledby={titleId}
      ref={element => { if (element && !element.open) element.showModal(); }}
      onCancel={event => { event.preventDefault(); setOpen(false); }}>
      <div className="split editor-header">
        <h2 id={titleId}>{name ? `${name}’s assignment grades` : 'Your assignment grades'}</h2>
        <button className="button secondary compact" onClick={() => setOpen(false)}>Close</button>
      </div>
      {entries.size ? <ul className="stack grade-list">{Array.from(entries.values()).map(assignment => {
        const attempt = attempts.get(assignment.id);
        const completed = Boolean(attempt?.completedAt);
        return <li className="list-row" key={assignment.id}>
          <div>
            {completed ? <a className="back" href={reviewPath(attempt.id)} onClick={() => setOpen(false)}>{assignment.title}</a>
              : <strong>{assignment.title}</strong>}
            <small>{completed ? 'Completed' : attempt ? 'In progress' : 'Not started'}</small>
          </div>
          <span className="grade-value">{completed ? attempt.maxScore === null ? 'Ungraded'
            : `${attempt.score} / ${attempt.maxScore} · ${percent(attempt.score, attempt.maxScore)}%` : '—'}</span>
        </li>;
      })}</ul> : <p className="muted">No assignments available yet.</p>}
    </dialog>}
  </div>;
}
