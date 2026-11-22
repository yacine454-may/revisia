import { Observable } from 'rxjs';

export interface SseEvent {
  event: string;
  data: string;
}

/**
 * [FRONTEND] Lit un flux SSE (text/event-stream) avec fetch.
 * On n'utilise pas EventSource car il ne permet ni POST ni l'en-tête Authorization (JWT).
 * Chaque événement "event: x / data: y" est émis dès qu'il arrive : c'est ce qui permet
 * l'affichage mot après mot de l'explication de l'IA.
 */
export function streamSse(url: string, token: string | null, body?: unknown): Observable<SseEvent> {
  return new Observable<SseEvent>((subscriber) => {
    const controller = new AbortController();
    const headers: Record<string, string> = { Accept: 'text/event-stream' };
    if (token) headers['Authorization'] = `Bearer ${token}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';

    fetch(url, {
      method: body === undefined ? 'GET' : 'POST',
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: controller.signal,
    })
      .then(async (response) => {
        if (!response.ok || !response.body) throw new Error(`Erreur ${response.status}`);
        const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
        let buffer = '';
        while (true) {
          const { value, done } = await reader.read();
          if (done) break;
          buffer += value.replace(/\r/g, '');
          let separator: number;
          // Un événement SSE se termine par une ligne vide.
          while ((separator = buffer.indexOf('\n\n')) >= 0) {
            const block = buffer.slice(0, separator);
            buffer = buffer.slice(separator + 2);
            const event = parseBlock(block);
            if (event) subscriber.next(event);
          }
        }
        subscriber.complete();
      })
      .catch((error) => {
        if (!controller.signal.aborted) subscriber.error(error);
      });

    return () => controller.abort(); // désabonnement = fermeture de la connexion
  });
}

function parseBlock(block: string): SseEvent | null {
  let event = 'message';
  const data: string[] = [];
  for (const line of block.split('\n')) {
    if (line.startsWith(':')) continue; // commentaire (battement de cœur)
    if (line.startsWith('event:')) event = line.slice(6).trim();
    else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''));
  }
  return data.length ? { event, data: data.join('\n') } : null;
}
