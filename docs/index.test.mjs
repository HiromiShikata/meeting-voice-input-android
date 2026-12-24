import test from "node:test";
import assert from "node:assert/strict";
import vm from "node:vm";
import { readFile } from "node:fs/promises";

const fallbackUrl = "https://github.com/HiromiShikata/meeting-voice-input-android/releases/latest/download/meeting-voice-input.apk";
const intentSuffix = `#Intent;scheme=meetingvoiceinput;package=com.hiromishikata.meetingvoiceinput;S.browser_fallback_url=${encodeURIComponent(fallbackUrl)};end`;

const cases = [
  {
    name: "opens with both decoded parameters in the required order",
    fragment: "updateCheckTimeUtc=12%3A34&minimumVersionCode=42",
    userAgent: "Mozilla/5.0 (Linux; Android 14) Chrome/120",
    message: "Opening the app.",
    intentQuery: "?updateCheckTimeUtc=12%3A34&minimumVersionCode=42",
    navigates: true,
  },
  {
    name: "opens with only the update check time",
    fragment: "updateCheckTimeUtc=00%3A00",
    userAgent: "Android",
    message: "Opening the app.",
    intentQuery: "?updateCheckTimeUtc=00%3A00",
    navigates: true,
  },
  {
    name: "opens with only the minimum version code",
    fragment: "minimumVersionCode=2147483647",
    userAgent: "Android Chrome",
    message: "Opening the app.",
    intentQuery: "?minimumVersionCode=2147483647",
    navigates: true,
  },
  {
    name: "opens with an empty fragment",
    fragment: "",
    userAgent: "Android",
    message: "Opening the app.",
    intentQuery: "",
    navigates: true,
  },
  {
    name: "rejects an update token",
    fragment: "updateToken=abc",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects an empty update token",
    fragment: "updateToken=",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects an invalid update check time",
    fragment: "updateCheckTimeUtc=9%3A30",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects an out of range update check time",
    fragment: "updateCheckTimeUtc=24%3A00",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects an out of range update check minute",
    fragment: "updateCheckTimeUtc=12%3A60",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects an update check time without a colon",
    fragment: "updateCheckTimeUtc=1130",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects each invalid minimum version code",
    fragment: "minimumVersionCode=0",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects an empty minimum version code",
    fragment: "minimumVersionCode=",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects a negative minimum version code",
    fragment: "minimumVersionCode=-1",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects a decimal minimum version code",
    fragment: "minimumVersionCode=1.5",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects a nonnumeric minimum version code",
    fragment: "minimumVersionCode=abc",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects a minimum version code above the limit",
    fragment: "minimumVersionCode=2147483648",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects an unknown key",
    fragment: "foo=1",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects a duplicate key",
    fragment: "minimumVersionCode=1&minimumVersionCode=2",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects a pair without an equals sign",
    fragment: "minimumVersionCode",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "rejects invalid percent encoding",
    fragment: "updateCheckTimeUtc=%E0%A4%A",
    userAgent: "Android",
    message: "This link is invalid.",
    intentQuery: null,
    navigates: false,
  },
  {
    name: "does not navigate outside Android Chrome",
    fragment: "updateCheckTimeUtc=12%3A34&minimumVersionCode=42",
    userAgent: "Mozilla/5.0 (X11; Linux x86_64) Chrome/120",
    message: "Please open this page in Chrome on Android.",
    intentQuery: null,
    navigates: false,
  },
];

test("handles setup link fragments", async () => {
  const source = await readFile(new URL("./index.html", import.meta.url), "utf8");
  const scriptStart = source.indexOf("<script>") + "<script>".length;
  const scriptEnd = source.indexOf("</script>", scriptStart);
  const script = source.slice(scriptStart, scriptEnd);

  for (const testCase of cases) {
    const messageElement = { textContent: "" };
    const openAppButton = {
      hidden: true,
      addEventListener() {},
    };
    const navigation = { href: null };
    const location = {
      hash: testCase.fragment === "" ? "#" : `#${testCase.fragment}`,
      pathname: "/meeting-voice-input-android/",
      search: "?source=test",
    };
    Object.defineProperty(location, "href", {
      get() {
        return navigation.href;
      },
      set(value) {
        navigation.href = value;
      },
    });
    const historyCalls = [];
    const context = {
      location,
      history: {
        replaceState(...argumentsList) {
          historyCalls.push(argumentsList);
        },
      },
      navigator: { userAgent: testCase.userAgent },
      document: {
        getElementById(id) {
          return id === "open-app" ? openAppButton : messageElement;
        },
      },
    };

    vm.runInNewContext(script, context);

    assert.equal(messageElement.textContent, testCase.message, testCase.name);
    assert.equal(Boolean(navigation.href), testCase.navigates, testCase.name);
    if (testCase.navigates) {
      assert.equal(navigation.href, `intent://setup${testCase.intentQuery}${intentSuffix}`, testCase.name);
    }
    assert.deepEqual(historyCalls, [[null, "", "/meeting-voice-input-android/?source=test"]], testCase.name);
  }
});

test("controls the manual open button", async () => {
  const source = await readFile(new URL("./index.html", import.meta.url), "utf8");
  const scriptStart = source.indexOf("<script>") + "<script>".length;
  const scriptEnd = source.indexOf("</script>", scriptStart);
  const script = source.slice(scriptStart, scriptEnd);
  const buttonCases = [
    {
      name: "reveals the button for a valid Android setup link",
      fragment: "updateCheckTimeUtc=12%3A34&minimumVersionCode=42",
      userAgent: "Mozilla/5.0 (Linux; Android 14) Chrome/120",
      intentQuery: "?updateCheckTimeUtc=12%3A34&minimumVersionCode=42",
      visible: true,
    },
    {
      name: "keeps the button hidden for an invalid setup link",
      fragment: "updateToken=abc",
      userAgent: "Android",
      intentQuery: null,
      visible: false,
    },
    {
      name: "keeps the button hidden outside Android",
      fragment: "updateCheckTimeUtc=12%3A34&minimumVersionCode=42",
      userAgent: "Mozilla/5.0 (X11; Linux x86_64) Chrome/120",
      intentQuery: null,
      visible: false,
    },
  ];

  for (const testCase of buttonCases) {
    const messageElement = { textContent: "" };
    const clickListeners = [];
    const openAppButton = {
      hidden: true,
      addEventListener(type, listener) {
        if (type === "click") {
          clickListeners.push(listener);
        }
      },
    };
    const navigation = { href: null };
    const location = {
      hash: `#${testCase.fragment}`,
      pathname: "/meeting-voice-input-android/",
      search: "?source=test",
    };
    Object.defineProperty(location, "href", {
      get() {
        return navigation.href;
      },
      set(value) {
        navigation.href = value;
      },
    });
    const context = {
      location,
      history: { replaceState() {} },
      navigator: { userAgent: testCase.userAgent },
      document: {
        getElementById(id) {
          return id === "open-app" ? openAppButton : messageElement;
        },
      },
    };

    vm.runInNewContext(script, context);

    assert.equal(openAppButton.hidden, !testCase.visible, testCase.name);
    assert.equal(clickListeners.length, testCase.visible ? 1 : 0, testCase.name);
    if (testCase.visible) {
      const intentUrl = `intent://setup${testCase.intentQuery}${intentSuffix}`;
      clickListeners[0]();
      assert.equal(navigation.href, intentUrl, testCase.name);
    }
  }
});
