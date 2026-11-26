# MeetMind

MeetMind turns meeting recordings into searchable transcripts, summaries, decisions, action items, and a follow-up email draft. It includes a React web app, a Java 21 / Spring Boot API, and MySQL storage.

## What works

- JWT signup, sign-in, session restore, and sign-out; passwords are stored with BCrypt.
- Per-account audio upload, meeting library, status, delete, and title editing.
- Asynchronous processing: FFmpeg prepares long recordings, Gemini transcribes them and returns structured summaries and actions.
- Meeting detail view with transcript search, summary sections, action status editing, follow-up email editing, and TXT/PDF export.
- Dashboard counts and duration totals, profile/theme settings, and a clearly labelled fictional sample meeting.
- Demo mode can be used without provider keys to explore the UI. Real transcription and analysis use the Gemini API key.

## Requirements

- Docker Desktop (for MySQL, or for the full stack)
- Java 21 and Maven (for running the API locally)
- Node.js 20+ and npm (for running the frontend locally)
- FFmpeg/FFprobe for local API runs that need long-file conversion and duration metadata. The backend Docker image installs FFmpeg.
- Gemini API key for live processing. Keep it in `.env`; never commit the file.

## Configure and start the database

From the project root:

```sh
cp .env.example .env
```

Edit `.env`: replace the example JWT and database passwords, then add `GEMINI_API_KEY` for live processing. MySQL uses host port `3307` because `3306` is commonly occupied on macOS. Start it:

```sh
docker compose up -d db
docker compose ps
```

Wait for the `meetmind-db-1` health status to become `healthy`.

## Run locally (recommended while developing)

Open three terminals from the project root.

Backend terminal:

```sh
cd backend
set -a
source ../.env
set +a
export STORAGE_DIR=../data/uploads
mvn spring-boot:run
```

Frontend terminal:

```sh
cd frontend
npm install
npm run dev
```

Open the URL Vite prints (normally `http://localhost:5173`). The frontend proxies `/api` requests to the backend at `http://localhost:8080`.

To stop a previously launched Spring app, focus its terminal and press **Ctrl+C** before starting another copy; otherwise port `8080` will already be in use.

## Run the full stack in Docker

After creating `.env` and starting Docker Desktop:

```sh
docker compose up --build
```

Open `http://localhost:5174`. The API is available at `http://localhost:8081`; MySQL remains published at `localhost:3307` for local tools. The Docker host ports avoid the `5173` and `8080` ports used by the local development setup. Use `docker compose down` to stop containers. Uploaded files live in the named Docker volume `uploads`; the MySQL data lives in `dbdata`.

## Process a recording

1. Create an account or sign in.
2. Upload an MP3, WAV, M4A, AAC, OGG, WebM, or FLAC audio recording (maximum 200 MB).
3. Select **Process**. The job runs in the background; the library refreshes status while it works.
4. Open the completed meeting for transcript search, summary, decisions, action items, follow-up draft, and exports.

Audio files are converted and split into chunks with FFmpeg before being sent to Gemini for transcription. Chunk boundaries may cause a little repeated or missing speech. The recording and transcript are sent to Google Gemini when **Process** is selected. Google may use submissions made through the free tier to improve its products; do not process sensitive recordings on that tier. Paid tier content is not used to improve Google's products according to its [Gemini API pricing and data use notes](https://ai.google.dev/gemini-api/docs/pricing). MeetMind does not identify real people by voice. The Gemini prompt asks it to use only information present in the transcript. Review generated content before sharing it.

If provider keys are missing, the UI explains why processing is unavailable and offers **Explore a sample meeting**. This sample is fictional and is not transcribed or sent to a provider.

## API overview

Authenticated routes use `Authorization: Bearer <token>`.

| Method | Route | Purpose |
| --- | --- | --- |
| `POST` | `/api/auth/signup` | Create an account |
| `POST` | `/api/auth/login` | Sign in |
| `GET` | `/api/auth/me` | Get the current profile |
| `GET` | `/api/dashboard` | Workspace totals and recent meetings |
| `GET` | `/api/meetings` | List the signed-in user's meetings |
| `GET` | `/api/meetings/capabilities` | Check provider configuration |
| `POST` | `/api/meetings` | Upload multipart field `file` |
| `GET` | `/api/meetings/{id}` | Fetch meeting details |
| `POST` | `/api/meetings/{id}/process` | Queue transcription and analysis |
| `PATCH` | `/api/meetings/{id}/title` | Rename a meeting |
| `PATCH` | `/api/meetings/{id}/actions/{actionId}` | Update an action item |
| `POST` | `/api/meetings/{id}/actions` | Add an action item |
| `DELETE` | `/api/meetings/{id}/actions/{actionId}` | Delete an action item |
| `PUT` | `/api/meetings/{id}/followup-email` | Save the email draft |
| `GET` | `/api/meetings/{id}/export.txt` | Download a text export |
| `GET` | `/api/meetings/{id}/export.pdf` | Download a PDF export |
| `DELETE` | `/api/meetings/{id}` | Delete a meeting and its audio |
| `POST` | `/api/demo/meeting` | Add one fictional sample to the user's workspace |
| `GET` | `/api/settings` | Read profile and theme |
| `PUT` | `/api/settings/profile` | Update name and email |
| `PATCH` | `/api/settings/theme` | Update theme |
| `PUT` | `/api/settings/password` | Change password |

Example signup and current-user calls:

```sh
curl -i -X POST http://localhost:8080/api/auth/signup \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Avery Example","email":"avery@example.com","password":"a-long-password"}'

curl http://localhost:8080/api/auth/me \
  -H 'Authorization: Bearer YOUR_TOKEN'
```

## Environment settings

See `.env.example` for the full list. Key options:

- `GEMINI_API_KEY`, `GEMINI_MODEL` (defaults to `gemini-3.5-flash`)
- `MEETMIND_DEMO_MODE=true` enables the fictional sample meeting route.
- `MAX_UPLOAD_MB`, `CHUNK_SECONDS`, `FFMPEG_PATH`, and `STORAGE_DIR` control upload and audio handling.
- `JWT_SECRET` must be a private random string (at least 32 characters); rotate the sample value before use beyond a local demo.

The application does not send recordings to AI providers until **Process** is selected. Deleting a meeting removes its uploaded audio. Keep `.env`, uploaded recordings, and database volumes private.

## Current limits

- Transcript timestamps and speaker labels depend on what the selected transcription model returns.
- The app creates an editable follow-up email draft; it does not send email.
- Audio/video meeting capture, calendar integrations, and cloud deployment are not included in this local MVP.
- Provider calls and database persistence need to be exercised in your environment with valid API keys and a running MySQL service.
