import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

interface GraphQlResponse<T> {
  data: T | null;
  errors?: { message: string }[];
}

/**
 * [FRONTEND] Client GraphQL minimal : une requête GraphQL est un simple POST {query, variables}.
 * Endpoints : /graphql (quiz-service : relecture) et /api/stats/graphql (attempt-service : tableau de bord).
 */
@Injectable({ providedIn: 'root' })
export class GraphQlService {
  private readonly http = inject(HttpClient);

  request<T>(endpoint: string, query: string, variables: Record<string, unknown> = {}): Observable<T> {
    return this.http.post<GraphQlResponse<T>>(endpoint, { query, variables }).pipe(
      map((res) => {
        if (res.errors?.length) throw new Error(res.errors[0].message);
        return res.data as T;
      }),
    );
  }
}
