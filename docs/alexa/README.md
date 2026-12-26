# Setting up the Alexa skill

HOMI's side is described in [ADR 0035](../adr/0035-alexa-voice.md). You need an Amazon developer account and a deployed HOMI with an `https` address, called `<homi>` below.

## 1. Create the skill

1. Open <https://developer.amazon.com/alexa/console/ask> and choose **Create Skill**. Use the Amazon account your Echo or Alexa app uses.
2. Name it, pick the language your Echo uses (for example English (IN)), then **Custom** model, **Provision your own** hosting and **Start from scratch**.
3. Under **Interaction Model → JSON Editor**, paste [`interaction-model.json`](interaction-model.json), save and choose **Build Model**. To support another English, add it under Language Settings and paste the same file there.
4. Under **Endpoint**, choose **HTTPS**, copy **Your Skill ID**, and enter `https://<homi>/api/v1/webhooks/alexa` as the default region. For a `*.onrender.com` address pick "My development endpoint is a sub-domain of a domain that has a wildcard certificate…".

## 2. Set up account linking

Make up a client ID (for example `homi-alexa`) and a long random client secret. One way to make the secret, in PowerShell:

```powershell
[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
```

Under **Account Linking**, turn on account linking and fill in:

| Field | Value |
|---|---|
| Authorization grant type | Auth Code Grant |
| Web Authorization URI | `https://<homi>/link-alexa` |
| Access Token URI | `https://<homi>/api/v1/voice/alexa/token` |
| Client ID, Client Secret | The two you made up |
| Authentication Scheme | HTTP Basic |
| Scope, Domain List | Leave empty |

Copy the **Alexa Redirect URLs** shown on that page (there are usually three).

## 3. Configure HOMI

Set these on the server (Render → Environment), then redeploy. Never commit the secret or send it in a chat.

| Variable | Value |
|---|---|
| `ALEXA_SKILL_ID` | The Skill ID, `amzn1.ask.skill.…` |
| `ALEXA_CLIENT_ID` | The client ID |
| `ALEXA_CLIENT_SECRET` | The client secret |
| `ALEXA_REDIRECT_URIS` | All the redirect URLs, separated by commas |

HOMI → Settings → Alexa says "Not linked" once all four are set, and "Alexa isn't available yet" while one is missing.

## 4. Try it

1. In the console's **Test** tab, choose **Development**.
2. In the Alexa app, open the skill under **Your Skills → Dev**, choose **Enable to use** and sign in to HOMI.
3. Say or type:
   - "ask my homi to add milk to the shopping list"
   - "ask my homi to remind me to pay rent tomorrow at 6 pm"
   - "ask my homi what do I need to do today"

Reminders arrive as HOMI notifications, so allow notifications in Settings on the device you use HOMI on.

## When something goes wrong

| What happens | Likely cause |
|---|---|
| "There was a problem with the requested skill's response" | HOMI is asleep or unreachable, or it refused the request. Look for "Alexa request rejected" in the server log |
| Every request gets `400` | `ALEXA_SKILL_ID` is not this skill's ID |
| "This link request isn't valid" on the linking page | `ALEXA_CLIENT_ID` differs from the console, or a redirect URL is missing |
| The Alexa app can't link after you agreed | The client secret or Access Token URI differs from the console |
| Alexa asks to link again | You unlinked, or changed your HOMI password |
| "Alexa, remind me to…" goes to Alexa's own reminders | Start with "ask my homi to…" |
