import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';

const FILE_LIMIT = 10_000_000;
const PUSH_LIMIT = 20_000_000;
const objectId = /^(?:[0-9a-f]{40}|[0-9a-f]{64})$/;
const isZero = value => /^0+$/.test(value);
const lines = value => value.trimEnd().split('\n').map(line => line.replace(/\r$/, '')).filter(Boolean);

function git(args, input) {
  return execFileSync('git', args, {
    encoding: 'utf8',
    input,
    maxBuffer: 64 * 1024 * 1024,
    env: { ...process.env, GIT_NO_REPLACE_OBJECTS: '1' },
  });
}

function knownObjects(ids) {
  const unique = [...new Set(ids)];
  if (unique.length === 0) return [];
  return lines(git(['cat-file', '--batch-check=%(objectname) %(objecttype)'], unique.join('\n') + '\n'))
    .filter(line => !line.endsWith(' missing'))
    .map(line => line.split(' ', 1)[0]);
}

function outgoingRefs(url) {
  const updates = lines(readFileSync(0, 'utf8')).map(line => {
    const [, local, , remote] = line.split(/\s+/);
    if (!objectId.test(local) || !objectId.test(remote)) throw new Error('Invalid pre-push ref update.');
    return { local, remote };
  });
  const tips = updates.map(({ local }) => local).filter(id => !isZero(id));
  if (tips.length === 0) return { tips, bases: [] };

  const advertised = lines(git(['ls-remote', '--refs', '--', url])).map(line => line.split('\t', 1)[0]);
  if (advertised.some(id => !objectId.test(id))) throw new Error('Invalid remote object ID.');
  const previous = updates.map(({ remote }) => remote).filter(id => !isZero(id));
  return { tips, bases: knownObjects([...previous, ...advertised]) };
}

function githubPush() {
  const { before, after, ref } = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8'));
  if (!objectId.test(before) || !objectId.test(after) || typeof ref !== 'string') {
    throw new Error('Invalid GitHub push event.');
  }
  if (isZero(after)) return { tips: [], bases: [] };
  if (!isZero(before)) {
    if (knownObjects([before]).length === 0) git(['fetch', '--no-tags', 'origin', before]);
    return { tips: [after], bases: [before] };
  }

  const checkedRef = ref.replace(/^refs\/heads\//, 'refs/remotes/origin/');
  const bases = lines(git(['for-each-ref', '--format=%(objectname) %(refname)', 'refs/remotes/origin', 'refs/tags']))
    .map(line => line.split(' '))
    .filter(([, name]) => name !== checkedRef && name !== 'refs/remotes/origin/HEAD')
    .map(([id]) => id);
  return { tips: [after], bases };
}

function check({ tips, bases }) {
  if (tips.length === 0) return;
  if (git(['rev-parse', '--is-shallow-repository']).trim() === 'true') {
    throw new Error('Full history is required for the size check. Fetch with git fetch --unshallow.');
  }

  const range = [...new Set(tips), ...bases.map(id => '^' + id)].join('\n') + '\n';
  const listing = lines(git(['rev-list', '--objects', '--stdin'], range));
  const objects = new Map(listing.map(line => [line.split(' ', 1)[0], line.slice(line.indexOf(' ') + 1)]));
  if (objects.size === 0) {
    console.log('Push size check passed: no new objects.');
    return;
  }

  const metadata = git(['cat-file', '--batch-check=%(objectname) %(objecttype) %(objectsize)'],
    [...objects.keys()].join('\n') + '\n');
  let bytes = 0;
  let count = 0;
  let failed = false;
  for (const line of lines(metadata)) {
    const [id, type, sizeText] = line.split(' ');
    const size = Number(sizeText);
    if (!Number.isSafeInteger(size) || size < 0) throw new Error('Git object size could not be determined.');
    if (type !== 'blob') continue;
    bytes += size;
    count += 1;
    if (size > FILE_LIMIT) {
      console.error(`${objects.get(id)} has ${size} bytes. The file limit is ${FILE_LIMIT} bytes.`);
      failed = true;
    }
  }
  if (bytes > PUSH_LIMIT) {
    console.error(`The push introduces ${bytes} bytes of file content. The push limit is ${PUSH_LIMIT} bytes.`);
    failed = true;
  }
  if (failed) process.exitCode = 1;
  else console.log(`Push size check passed: ${count} new file objects, ${bytes} bytes.`);
}

try {
  const [mode, url] = process.argv.slice(2);
  if (mode === 'pre-push' && url) check(outgoingRefs(url));
  else if (mode === 'github') check(githubPush());
  else throw new Error('Expected pre-push <remote-url> or github.');
} catch (error) {
  console.error(`Push size check failed: ${error.message}`);
  process.exitCode = 1;
}
