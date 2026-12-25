import test from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { spawnSync } from "node:child_process";

const worktreePath = process.cwd();
const gradlePath = join(worktreePath, "gradlew");
const initScriptPath = join(worktreePath, "scripts", "maven-central-mirror.init.gradle");

test("places the Maven Central mirror first and configures every Test task", () => {
  const fixtureDirectory = mkdtempSync(join(tmpdir(), "maven-central-mirror-"));

  try {
    writeFileSync(
      join(fixtureDirectory, "settings.gradle"),
      `pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "maven-central-mirror-fixture"
`,
    );
    writeFileSync(
      join(fixtureDirectory, "build.gradle"),
      `plugins {
  id "java"
}

tasks.register("printRepositories") {
  doLast {
    gradle.settings.pluginManagement.repositories.each { repository ->
      println("plugin-repository: " + repository.name + "|" + repository.url)
    }
    gradle.settings.dependencyResolutionManagement.repositories.each { repository ->
      println("dependency-repository: " + repository.name + "|" + repository.url)
    }
    def testSystemProperties = tasks.getByName("test").systemProperties
    println("test-system-property: robolectric.dependency.repo.url=" + testSystemProperties["robolectric.dependency.repo.url"])
    println("test-system-property: robolectric.dependency.repo.id=" + testSystemProperties["robolectric.dependency.repo.id"])
  }
}
`,
    );

    const result = spawnSync(
      gradlePath,
      ["--no-daemon", "--offline", "--init-script", initScriptPath, "printRepositories"],
      {
        cwd: fixtureDirectory,
        env: { ...process.env },
        encoding: "utf8",
      },
    );
    const output = `${result.stdout}${result.stderr}`;

    assert.equal(result.status, 0, output);
    assert.match(
      output,
      /plugin-repository: mavenCentralMirror\|https:\/\/maven-central\.storage-download\.googleapis\.com\/maven2\/\nplugin-repository: Google\|https:\/\/dl\.google\.com\/dl\/android\/maven2\/?\nplugin-repository: MavenRepo\|https:\/\/repo\.maven\.apache\.org\/maven2\/?\nplugin-repository: Gradle Central Plugin Repository\|https:\/\/plugins\.gradle\.org\/m2\/?/,
    );
    assert.match(
      output,
      /dependency-repository: mavenCentralMirror\|https:\/\/maven-central\.storage-download\.googleapis\.com\/maven2\/\ndependency-repository: Google\|https:\/\/dl\.google\.com\/dl\/android\/maven2\/?\ndependency-repository: MavenRepo\|https:\/\/repo\.maven\.apache\.org\/maven2\/?/,
    );
    assert.match(output, /test-system-property: robolectric\.dependency\.repo\.url=https:\/\/maven-central\.storage-download\.googleapis\.com\/maven2/);
    assert.match(output, /test-system-property: robolectric\.dependency\.repo\.id=mavenCentralMirror/);
  } finally {
    rmSync(fixtureDirectory, { recursive: true, force: true });
  }
});
