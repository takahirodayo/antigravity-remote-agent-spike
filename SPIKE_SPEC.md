# Android to Antigravity CLI Spike

## Purpose

Verify whether a native Android app can invoke the Antigravity CLI (agy) and start a Remote Agent session. The experiment is about the execution path from an Android app to the CLI, not building an app with Antigravity Mobile.

## Minimal test

- Android app invokes Termux RunCommandService.
- Termux starts an Ubuntu userspace through proot-distro.
- Ubuntu runs agy --version or agy --remote-agent.
- The interactive CLI session is shown in Termux.

## Device prerequisites

1. Install Termux.
2. In Termux, install proot-distro and create an Ubuntu environment.
3. Install and authenticate Antigravity CLI (agy) inside Ubuntu.
4. Enable external-app command execution by setting allow-external-apps=true in ~/.termux/termux.properties, then restart Termux.
5. Install this spike app and grant its Termux RunCommand permission if prompted.

The official CLI installer documents Linux, macOS, ChromeOS/Googlebook, and Windows, not Android. This spike therefore tests agy inside a Linux userspace on Android, not a native Android binary.

## Acceptance

- Tapping agy --version from the Android app opens Termux and displays the CLI version.
- Tapping Remote Agent を起動 opens the interactive agy --remote-agent session.
- Record Termux permission, Android background-execution, proot, architecture, or CLI compatibility blockers.

## Out of scope

- Task-list features.
- Antigravity Mobile UI automation.
- A custom backend or Remote Agents API client.
- Production architecture or Pokke integration implementation.
