import assert from 'node:assert/strict';
import { execFile } from 'node:child_process';
import { mkdtemp, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { promisify } from 'node:util';
import test from 'node:test';
import { buildReleaseNotes, isReleaseNoteMissing, releaseNoteItems } from './release-notes.mjs';

const execFileAsync = promisify(execFile);
const scriptPath = new URL('./release-notes.mjs', import.meta.url).pathname;

test('releaseNoteItems reads only the bullets of the Release note section', () => {
  const cases = [
    {
      body: '## Summary\n- not a note\n\n## Release note\n- first change\n- second change\n\n## Test\n- not a note\n',
      expected: ['first change', 'second change'],
    },
    { body: '## Release note\n- last section change', expected: ['last section change'] },
    { body: '## Summary\n- only a summary\n', expected: [] },
    { body: '## Release note\nno bullet here\n', expected: [] },
    { body: null, expected: [] },
  ];
  cases.forEach(({ body, expected }) => assert.deepEqual(releaseNoteItems(body), expected));
});

test('buildReleaseNotes lists the notes of pull requests merged after the previous release, oldest first', () => {
  const previous = '2026-12-27T21:29:46Z';
  const pullRequests = [
    { number: 15, mergedAt: '2026-12-27T20:00:00Z', files: [{ path: 'app/src/main/java/Example.kt' }], body: '## Release note\n- before the previous release' },
    { number: 17, mergedAt: '2026-12-28T09:00:00Z', files: [{ path: 'app/src/main/java/Example.kt' }], body: '## Release note\n- newer change' },
    { number: 16, mergedAt: '2026-12-28T08:00:00Z', files: [{ path: 'app/src/main/java/Example.kt' }], body: '## Release note\n- older change\n- second item' },
  ];
  assert.equal(buildReleaseNotes(previous, pullRequests), '- older change\n- second item\n- newer change\n');
});

test('buildReleaseNotes rejects a merged pull request without a release note', () => {
  const pullRequests = [{ number: 18, mergedAt: '2026-12-28T10:00:00Z', files: [{ path: 'app/src/main/java/Example.kt' }], body: '## Summary\n- no note' }];
  assert.throws(() => buildReleaseNotes('2026-12-27T21:29:46Z', pullRequests), /pull request #18 has no "## Release note" bullets/);
});

test('buildReleaseNotes skips pull requests that do not change a released path, with or without a note', () => {
  const previous = '2026-12-27T21:29:46Z';
  const pullRequests = [
    { number: 19, mergedAt: '2026-12-28T11:00:00Z', files: [{ path: 'README.md' }], body: '## Summary\n- docs only' },
    { number: 20, mergedAt: '2026-12-28T12:00:00Z', files: [{ path: 'scripts/release-notes.mjs' }, { path: 'app/build.gradle.kts' }], body: '## Release note\n- kept change' },
  ];
  assert.equal(buildReleaseNotes(previous, pullRequests), '- kept change\n');
});

test('buildReleaseNotes rejects an invalid previous release date and an empty result', () => {
  assert.throws(() => buildReleaseNotes('not a date', []), /invalid previous release date/);
  assert.throws(() => buildReleaseNotes('2026-12-27T21:29:46Z', []), /no pull request merged since the previous release/);
});

test('the command prints the release body from a merged pull request file', async () => {
  const directory = await mkdtemp(join(tmpdir(), 'release-notes-test-'));
  const inputPath = join(directory, 'merged.json');
  await writeFile(
    inputPath,
    JSON.stringify([{ number: 16, mergedAt: '2026-12-28T08:00:00Z', files: [{ path: 'app/src/main/java/Example.kt' }], body: '## Release note\n- a user-facing change' }]),
  );
  const { stdout } = await execFileAsync(process.execPath, [scriptPath, '2026-12-27T21:29:46Z', inputPath]);
  assert.equal(stdout, '- a user-facing change\n');
});

test('isReleaseNoteMissing requires a note only for a pull request that changes a released path', () => {
  const cases = [
    { files: [{ path: 'app/src/main/java/Example.kt' }], body: '## Summary\n- no note', expected: true },
    { files: [{ path: 'app/src/main/java/Example.kt' }], body: '## Release note\n- has a note', expected: false },
    { files: [{ path: 'README.md' }], body: '## Summary\n- no note', expected: false },
  ];
  cases.forEach(({ files, body, expected }) => assert.equal(isReleaseNoteMissing({ files, body }), expected));
});

test('the check command exits 1 without a release note on a released path and 0 otherwise', async () => {
  const directory = await mkdtemp(join(tmpdir(), 'release-note-check-test-'));
  const cases = [
    { name: 'missing', body: '## Summary\n- no note', expectedCode: 1 },
    { name: 'present', body: '## Release note\n- user-facing change', expectedCode: 0 },
  ];
  for (const { name, body, expectedCode } of cases) {
    const inputPath = join(directory, `${name}.json`);
    await writeFile(inputPath, JSON.stringify({ files: [{ path: 'app/build.gradle.kts' }], body }));
    const code = await execFileAsync(process.execPath, [scriptPath, '--check-pull-request', inputPath]).then(
      () => 0,
      (error) => error.code,
    );
    assert.equal(code, expectedCode, name);
  }
});
