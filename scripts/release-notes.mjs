import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

export function releaseNoteItems(body) {
  const match = /^## Release note[ \t]*\r?\n([\s\S]*?)(?=^## |(?![\s\S]))/m.exec(body ?? '');
  if (match === null) return [];
  return match[1]
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter((line) => line.startsWith('- '))
    .map((line) => line.slice(2).trim());
}

const releasedPath = /^(app\/|verification\/|gradle\/|gradlew(\.bat)?$|build\.gradle\.kts$|settings\.gradle\.kts$|gradle\.properties$|\.github\/workflows\/release\.yml$)/;

export function changesReleasedPath(pullRequest) {
  return pullRequest.files.some((file) => releasedPath.test(file.path));
}

export function isReleaseNoteMissing(pullRequest) {
  return changesReleasedPath(pullRequest) && releaseNoteItems(pullRequest.body).length === 0;
}

export function buildReleaseNotes(previousPublishedAt, pullRequests) {
  const since = Date.parse(previousPublishedAt);
  if (Number.isNaN(since)) throw new Error(`invalid previous release date: ${previousPublishedAt}`);
  const merged = pullRequests
    .filter((pullRequest) => Date.parse(pullRequest.mergedAt) > since)
    .filter(changesReleasedPath)
    .sort((a, b) => Date.parse(a.mergedAt) - Date.parse(b.mergedAt));
  const bullets = merged.flatMap((pullRequest) => {
    const items = releaseNoteItems(pullRequest.body);
    if (items.length === 0) throw new Error(`pull request #${pullRequest.number} has no "## Release note" bullets`);
    return items;
  });
  if (bullets.length === 0) throw new Error('no pull request merged since the previous release has a release note');
  return `${bullets.map((bullet) => `- ${bullet}`).join('\n')}\n`;
}

if (process.argv[1] !== undefined && import.meta.url === pathToFileURL(process.argv[1]).href) {
  if (process.argv[2] === '--check-pull-request') {
    const pullRequest = JSON.parse(readFileSync(process.argv[3], 'utf8'));
    if (isReleaseNoteMissing(pullRequest)) {
      console.error('This pull request changes released files, so its body needs a "## Release note" section with at least one "- " bullet.');
      process.exit(1);
    }
    process.exit(0);
  }
  const [previousPublishedAt, pullRequestsPath] = process.argv.slice(2);
  if (previousPublishedAt === undefined || pullRequestsPath === undefined) {
    console.error('usage: release-notes.mjs <previous release publishedAt> <merged pull requests JSON file>');
    process.exit(2);
  }
  const pullRequests = JSON.parse(readFileSync(pullRequestsPath, 'utf8'));
  process.stdout.write(buildReleaseNotes(previousPublishedAt, pullRequests));
}
