# Photo server (Cloudflare Worker)

The app sends a food photo here. This server asks Claude which dish it is and sends the answer back,
so the app can ask the rider "Ravi, is this chicken biryani?" (Yes / No).
The Claude API key is kept only on Cloudflare. It is never in the app or in this repository.

## Put it online (about 10 minutes, once)

You need: a free Cloudflare account, your Claude API key, and Node.js on your Mac.

1. **Node.js**: open Terminal and type `node -v`. If it says "command not found", install the LTS version from nodejs.org, then open a new Terminal window.
2. **Go to this folder**: type `cd ` (with a space), drag the `photo-server` folder from Finder into the Terminal window, press Enter.
3. **Sign in to Cloudflare**: `npx wrangler login` — a browser page opens; click **Allow**. (If asked to install wrangler, type `y`.)
4. **Upload the server**: `npx wrangler deploy` — at the end it prints the address, like `https://rider-photos.<your-name>.workers.dev`. Copy it.
5. **Add the Claude key**: `npx wrangler secret put ANTHROPIC_API_KEY` — paste your key (starts with `sk-ant-`), press Enter. Nothing shows while you paste; that is normal.
6. **Add the app password**: `npx wrangler secret put APP_TOKEN` — paste the value after `riderPhotoAppToken=` in the project's `gradle.properties` file, press Enter.
7. Send the address from step 4 to Claude (it is not secret). Claude puts it into the app.

## Change the AI model

In `wrangler.toml`, `MODEL = "claude-haiku-5-5"` is the cheapest. For better recognition use `"claude-sonnet-5-5"`, then run `npx wrangler deploy` again.

## If the key ever leaks

Delete the key on platform.claude.com, create a new one, and run step 5 again. The app does not need to change.

## Tests

`npm test` (checks the server with a pretend Claude; needs no key).
