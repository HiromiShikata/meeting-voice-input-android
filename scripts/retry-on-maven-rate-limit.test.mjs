import test from "node:test";
import assert from "node:assert/strict";
import { chmodSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { spawnSync } from "node:child_process";

const scriptPath = join(process.cwd(), "scripts", "retry-on-maven-rate-limit.sh");

const cases = [
  {
    name: "succeeds on the first attempt",
    plan: ["success"],
    exitCode: 0,
    invocationCount: 1,
  },
  {
    name: "retries after a 429 and succeeds",
    plan: ["429", "success"],
    exitCode: 0,
    invocationCount: 2,
  },
  {
    name: "stops after three 429 attempts",
    plan: ["429", "429", "429"],
    exitCode: 1,
    invocationCount: 3,
  },
  {
    name: "does not retry a non-429 failure",
    plan: ["failure"],
    exitCode: 1,
    invocationCount: 1,
  },
];

for (const testCase of cases) {
  test(testCase.name, () => {
    const temporaryDirectory = mkdtempSync(join(tmpdir(), "retry-on-maven-rate-limit-"));
    const counterPath = join(temporaryDirectory, "invocations");
    const planPath = join(temporaryDirectory, "plan");
    const logPath = join(temporaryDirectory, "attempt.log");
    const stubPath = join(temporaryDirectory, "stub-command");

    try {
      writeFileSync(planPath, `${testCase.plan.join("\n")}\n`);
      writeFileSync(counterPath, "");
      writeFileSync(
        stubPath,
        `#!/usr/bin/env bash
set -eu
invocation_count=$(wc -l < "$COUNTER_FILE")
invocation_count=$((invocation_count + 1))
printf '%s\\n' "$invocation_count" >> "$COUNTER_FILE"
plan=$(sed -n "\${invocation_count}p" "$PLAN_FILE")
if [ "$plan" = "429" ]; then
  printf '%s\\n' 'status code 429'
  exit 1
fi
if [ "$plan" = "failure" ]; then
  printf '%s\\n' 'command failed'
  exit 2
fi
printf '%s\\n' 'command succeeded'
`,
      );
      chmodSync(stubPath, 0o755);

      const result = spawnSync("bash", [scriptPath, logPath, stubPath], {
        env: {
          ...process.env,
          COUNTER_FILE: counterPath,
          PLAN_FILE: planPath,
          RETRY_DELAY_SECONDS: "0",
        },
        encoding: "utf8",
      });

      assert.equal(result.status, testCase.exitCode);
      const invocations = readFileSync(counterPath, "utf8").trim().split("\n").filter(Boolean);
      assert.equal(invocations.length, testCase.invocationCount);
    } finally {
      rmSync(temporaryDirectory, { recursive: true, force: true });
    }
  });
}
