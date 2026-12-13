import { Observable } from 'rxjs';

export interface SseEvent { event: string; data: string; }

/**
 * [FRONTEND] Lit un flux SSE (text/event-stream) avec fetch.
 * EventSource ne convient pas : il ne permet ni POST ni l'en-tête Authorization (JWT).
 * Chaque événement est émis dès qu'il arrive : c'est ce qui permet l'affichage mot après mot.
 */
// [EXPLICATION] SSE = le serveur envoie des messages au navigateur au fur et à mesure, sur une connexion qui
// reste ouverte.
// Utilisé pour : les notifications « Brouillon prêt » et l'explication de l'IA affichée mot après mot.
export function streamSse(url: string, token: string | null, body?: object): Observable<SseEvent> {
  return new Observable<SseEvent>((subscriber) => {
    const controller = new AbortController();
    const headers: Record<string, string> = { Accept: 'text/event-stream', 'Content-Type': 'application/json' };
    if (token) headers['Authorization'] = `Bearer ${token}`;

    // [EXPLICATION] Ouvre la connexion avec le jeton JWT, puis lit le flux morceau par morceau.
    fetch(url, { method: body ? 'POST' : 'GET', headers, body: body && JSON.stringify(body), signal: controller.signal })
      .then(async (response) => {
        if (!response.ok || !response.body) throw new Error(`Erreur ${response.status}`);
        const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
        let buffer = '';
        for (let chunk = await reader.read(); !chunk.done; chunk = await reader.read()) {
          buffer += chunk.value.replace(/\r/g, '');
          const blocks = buffer.split('\n\n'); // un événement se termine par une ligne vide
          buffer = blocks.pop()!;              // le dernier morceau est peut-être incomplet
          for (const block of blocks) {
            const event = parseEvent(block);
            if (event) subscriber.next(event);
          }
        }
        subscriber.complete();
      })
      .catch((error) => controller.signal.aborted || subscriber.error(error));

    return () => controller.abort(); // se désabonner = fermer la connexion
  });
}

/** "event: x\ndata: y" → { event: 'x', data: 'y' }. Les lignes ":" (battement de cœur) sont ignorées. */
// [EXPLICATION] Découpe un message SSE (lignes event: et data:) en objet { event, data }.
function parseEvent(block: string): SseEvent | null {
  let event = 'message';
  const data: string[] = [];
  for (const line of block.split('\n')) {
    if (line.startsWith('event:')) event = line.slice(6).trim();
    else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''));
  }
  return data.length ? { event, data: data.join('\n') } : null;
}
