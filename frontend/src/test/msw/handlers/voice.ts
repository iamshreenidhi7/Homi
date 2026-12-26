import { http, HttpResponse } from 'msw';
import type { AlexaAuthorization, AlexaStatus, AuthorizeAlexaRequest } from '@/api/contract';
import { db, nowIso, save } from '../db';
import { BASE, body, guard, noContent, problem, requireUser } from '../http';

/** API.md §8.13. The mock links at once; the real link is made when Amazon exchanges the code. */
export const voiceHandlers = [
  http.get(`${BASE}/voice/alexa`, guard(({ request }) => {
    const linkedAt = db.alexaLinks[requireUser(request).id] ?? null;
    return HttpResponse.json({ available: true, linked: linkedAt !== null, linkedAt } satisfies AlexaStatus);
  })),
  http.post(`${BASE}/voice/alexa/authorization`, guard(async ({ request }) => {
    const user = requireUser(request);
    const b = await body<AuthorizeAlexaRequest>(request);
    if (!/^https:\/\/(layla|pitangui)\.amazon\.com\//.test(b.redirectUri)) return problem(400, 'VALIDATION_FAILED');
    db.alexaLinks[user.id] = nowIso();
    save();
    const redirectUrl = `${b.redirectUri}?state=${encodeURIComponent(b.state)}&code=mock-code`;
    return HttpResponse.json({ redirectUrl } satisfies AlexaAuthorization);
  })),
  http.delete(`${BASE}/voice/alexa`, guard(({ request }) => {
    delete db.alexaLinks[requireUser(request).id];
    save();
    return noContent();
  })),
];
