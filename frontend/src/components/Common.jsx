export const display = value => value ? value.toLowerCase().replaceAll('_', ' ') : 'Unavailable';
export const percent = (count, total) => total ? Math.round(100 * count / total) : 0;

export function ErrorMessage({ error, retry }) {
  if (!error) return null;
  return <div className="notice error" role="alert">
    <div>{error.message}
      {Object.keys(error.fields || {}).length > 0 && <ul className="field-errors">
        {Object.entries(error.fields).map(([field, message]) => <li key={field}>{field} {message}</li>)}
      </ul>}
    </div>
    {retry && <button className="button secondary compact" onClick={retry}>Retry</button>}
  </div>;
}

export function Resource({ resource, label, children }) {
  if (resource.loading) return <p role="status" className="muted">Loading {label}…</p>;
  if (resource.error) return <ErrorMessage error={resource.error} retry={resource.reload} />;
  return children(resource.data);
}

export function ProgressBar({ value, label, color = 'lime' }) {
  return <progress className={`meter ${color}`} value={value} max={100} aria-label={label} />;
}

export function Connection({ resource }) {
  let label = 'Checking connection';
  let tone = 'neutral';
  if (resource.error) {
    label = resource.error.code === 'ORCHESTRATOR_NOT_CONFIGURED' ? 'Not configured'
      : resource.error.code === 'ORCHESTRATOR_TIMEOUT' ? 'Connection timed out'
      : ['ORCHESTRATOR_REJECTED', 'ORCHESTRATOR_INVALID_RESPONSE', 'LAB_NOT_FOUND', 'CONFLICT'].includes(resource.error.code)
        ? 'Orchestrator response error' : 'Unavailable';
    tone = 'error';
  } else if (resource.data) {
    label = 'Connected';
    tone = 'good';
  }
  return <span className={`status ${tone}`} role="status"><span aria-hidden="true" />{label}</span>;
}

