# CourtPulse v2 Online Mode & Web Spectator Setup

CourtPulse works **100% offline** by default. Follow these 3 steps to enable optional organizer cloud sync and zero-login live Web Mode viewing:

1. **Create Tables & Security Policies**
   - Open your Supabase project → **SQL Editor** → paste and run `supabase/schema.sql`.
   - This enables Row-Level Security so only the organizer who owns a record can edit it, while `live_rooms` are readable by anyone with the room code.

2. **Configure Android Secrets**
   - In the AI Studio **Secrets panel**, add:
     - `SUPABASE_URL` — your `https://<project-ref>.supabase.co` URL
     - `SUPABASE_ANON_KEY` — your project's public `anon` key
     - `SPECTATOR_WEB_URL` — (optional) where you host `spectator-web/index.html`

3. **Host Read-Only Web Mode**
   - Set `DEFAULT_SUPABASE_URL` and `DEFAULT_SUPABASE_ANON_KEY` at the top of `supabase/spectator-web/index.html`.
   - Deploy that single HTML file to any static host (Netlify, Vercel, GitHub Pages, or Cloudflare Pages).
   - Share links in the format `https://your-host/?room=CP4K9X` — players and fans can watch without signing in.
