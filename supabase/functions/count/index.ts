// Entry point of the "count" edge function; the logic is in handler.ts (tested in supabase/tests).
import { handle } from "./handler.ts";

Deno.serve((req) => handle(req, { env: (n) => Deno.env.get(n), fetch }));
