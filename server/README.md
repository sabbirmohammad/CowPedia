# CowPedia Gemini server

Requires Node.js 22 or later. Configure the following on the server.

| Setting | Value |
| --- | --- |
| `GEMINI_API_KEY` | Gemini API key from the Google AI Studio project |
| `COWPEDIA_ACCESS_TOKEN` | Separate random access code, 32–128 URL-safe characters |
| `GEMINI_MODEL` | Optional model override. Defaults to `gemini-3.1-flash-lite` |
| `HOST` and `PORT` | Defaults to `127.0.0.1` and `8787` |

## Local Android test

From the project root, start the service in a private terminal. Paste the Google key only at the hidden prompt. Generate a separate temporary access code.

```sh
printf 'Gemini API key: '
stty -echo
IFS= read -r GEMINI_API_KEY
stty echo
printf '\n'
export GEMINI_API_KEY
export COWPEDIA_ACCESS_TOKEN="$(openssl rand -hex 32)"
printf 'Temporary CowPedia access code: %s\n' "$COWPEDIA_ACCESS_TOKEN"
node server/index.mjs
```

In another terminal, run `adb reverse tcp:8787 tcp:8787`. Install the debug APK, open the organizer from the symptom summary and use `http://127.0.0.1:8787` with the temporary access code. The debug build permits cleartext to this loopback address. The release build requires HTTPS.

Use `node --test server/gemini.test.mjs` for tests requiring no API credential.

## Deploy for installed phones

Serve this directory as a Node service behind a managed HTTPS ingress. A container can be built with `docker build -t cowpedia-gemini server`. Inject the credentials at runtime through your host's secret settings. Point the ingress to port 8787 and use `GET /healthz` for its health check. Provide the HTTPS origin and the separate access code to trusted app users. Rotate a disclosed Google key in AI Studio before deploying.

The endpoint caps request size and note length and limits each server instance to 10 calls per minute and two concurrent calls. A temporary Gemini failure or invalid response gets one retry within a 20-second budget. Quota, credential, and safety failures leave the original notes available in CowPedia. Keep the service behind the HTTPS ingress and disable request-body logging there. The service sends the user-approved lines to Google. It keeps no note history. Before opening a public deployment, add per-user authentication and quota enforcement at the ingress and review Google's data terms for the chosen project.

## Use a managed server in signed Android builds

Deploy the container over HTTPS and store the rotated Gemini key and a separate CowPedia access code in the hosting provider's secrets. The app uses the server origin only. For GitHub releases, set the repository Actions variable `COWPEDIA_GEMINI_URL` to the deployed HTTPS origin, then run the Android workflow. For a local signed build, pass `-PgeminiServerUrl=https://your-actual-origin` to Gradle. The app will preselect the managed connection and hide the manual server field. A user may remember the CowPedia access code locally using Android Keystore and remove it from the organizer. Changing the server never carries its saved access code to the new address.

For a small deployment, issue the server access code directly to trusted users. An open public deployment needs individual sign-in and per-user limits. Keep the Gemini key and access codes out of Actions variables and Android build parameters.
