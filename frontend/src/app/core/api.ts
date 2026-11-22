import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { AuthService } from './auth.service';
import { GraphQlService } from './graphql.service';
import {
  AttemptResult, AttemptSummary, Course, Difficulty, QuestionInput, QuizStats, QuizSummary,
  StudentQuiz, TeacherQuestion, TeacherQuiz, User,
} from './models';
import { SseEvent, streamSse } from './sse';

/*
 * [FRONTEND] Accès au backend. Tout passe par la gateway (/api/** relayé par proxy.conf.json en dev).
 * Un service Angular par microservice, pour que la correspondance soit évidente.
 */

/** user-service (REST) */
@Injectable({ providedIn: 'root' })
export class UserApi {
  private readonly http = inject(HttpClient);

  uploadAvatar(file: File): Observable<User> {
    const form = new FormData();
    form.append('file', file);
    return this.http.put<User>('/api/users/me/avatar', form);
  }
}

/** course-service (REST : dépôt de fichiers en multipart) */
@Injectable({ providedIn: 'root' })
export class CourseApi {
  private readonly http = inject(HttpClient);

  all(): Observable<Course[]> {
    return this.http.get<Course[]>('/api/courses');
  }

  mine(): Observable<Course[]> {
    return this.http.get<Course[]>('/api/courses/mine');
  }

  create(title: string, description: string, pdf: File, cover: File | null): Observable<Course> {
    const form = new FormData();
    form.append('title', title);
    form.append('description', description);
    form.append('pdf', pdf);
    if (cover) form.append('cover', cover);
    return this.http.post<Course>('/api/courses', form);
  }
}

/** quiz-service : REST pour les actions, GraphQL pour la relecture, SSE pour les notifications. */
@Injectable({ providedIn: 'root' })
export class QuizApi {
  private readonly http = inject(HttpClient);
  private readonly graphql = inject(GraphQlService);
  private readonly auth = inject(AuthService);

  // ----- REST -----
  generate(courseId: number, questionCount: number, difficulty: Difficulty): Observable<QuizSummary> {
    return this.http.post<QuizSummary>('/api/quizzes', { courseId, questionCount, difficulty });
  }

  mine(): Observable<QuizSummary[]> {
    return this.http.get<QuizSummary[]>('/api/quizzes/mine');
  }

  publish(id: string | number): Observable<QuizSummary> {
    return this.http.post<QuizSummary>(`/api/quizzes/${id}/publish`, {});
  }

  retry(id: number): Observable<QuizSummary> {
    return this.http.post<QuizSummary>(`/api/quizzes/${id}/retry`, {});
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/quizzes/${id}`);
  }

  uploadQuestionImage(questionId: string, file: File): Observable<TeacherQuestion> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<TeacherQuestion>(`/api/quizzes/questions/${questionId}/image`, form);
  }

  published(courseId?: number): Observable<QuizSummary[]> {
    const params: Record<string, number> = courseId ? { courseId } : {};
    return this.http.get<QuizSummary[]>('/api/quizzes/published', { params });
  }

  play(id: number): Observable<StudentQuiz> {
    return this.http.get<StudentQuiz>(`/api/quizzes/${id}/play`);
  }

  /** SSE : notifications « brouillon prêt / échec » pour l'enseignant connecté. */
  events(): Observable<SseEvent> {
    return streamSse('/api/quizzes/events', this.auth.token());
  }

  // ----- GraphQL (relecture) -----
  private static readonly QUESTION_FIELDS = 'id statement explanation imageUrl position aiGenerated choices { id text correct }';

  review(id: string | number): Observable<TeacherQuiz> {
    return this.graphql
      .request<{ quiz: TeacherQuiz }>('/graphql',
        `query($id: ID!) { quiz(id: $id) { id courseId title difficulty status failureReason
           questions { ${QuizApi.QUESTION_FIELDS} } } }`, { id })
      .pipe(map((d) => d.quiz));
  }

  updateQuestion(id: string, input: QuestionInput): Observable<TeacherQuestion> {
    return this.graphql
      .request<{ updateQuestion: TeacherQuestion }>('/graphql',
        `mutation($id: ID!, $input: QuestionInput!) { updateQuestion(id: $id, input: $input) { ${QuizApi.QUESTION_FIELDS} } }`,
        { id, input })
      .pipe(map((d) => d.updateQuestion));
  }

  addQuestion(quizId: string, input: QuestionInput): Observable<TeacherQuestion> {
    return this.graphql
      .request<{ addQuestion: TeacherQuestion }>('/graphql',
        `mutation($quizId: ID!, $input: QuestionInput!) { addQuestion(quizId: $quizId, input: $input) { ${QuizApi.QUESTION_FIELDS} } }`,
        { quizId, input })
      .pipe(map((d) => d.addQuestion));
  }

  deleteQuestion(id: string): Observable<boolean> {
    return this.graphql
      .request<{ deleteQuestion: boolean }>('/graphql', `mutation($id: ID!) { deleteQuestion(id: $id) }`, { id })
      .pipe(map((d) => d.deleteQuestion));
  }

  rename(id: string, title: string): Observable<string> {
    return this.graphql
      .request<{ renameQuiz: { title: string } }>('/graphql',
        `mutation($id: ID!, $title: String!) { renameQuiz(id: $id, title: $title) { title } }`, { id, title })
      .pipe(map((d) => d.renameQuiz.title));
  }
}

/** attempt-service : REST (tentatives) + GraphQL (statistiques). */
@Injectable({ providedIn: 'root' })
export class AttemptApi {
  private readonly http = inject(HttpClient);
  private readonly graphql = inject(GraphQlService);

  submit(quizId: number, answers: { questionId: number; choiceId: number | null }[]): Observable<AttemptResult> {
    return this.http.post<AttemptResult>('/api/attempts', { quizId, answers });
  }

  mine(): Observable<AttemptSummary[]> {
    return this.http.get<AttemptSummary[]>('/api/attempts/mine');
  }

  resultForQuiz(quizId: number): Observable<AttemptResult> {
    return this.http.get<AttemptResult>(`/api/attempts/quiz/${quizId}`);
  }

  stats(quizId: number): Observable<QuizStats> {
    return this.graphql
      .request<{ quizStats: QuizStats }>('/api/stats/graphql',
        `query($quizId: ID!) { quizStats(quizId: $quizId) {
           quizId title attemptCount averageGrade20 bestGrade20 worstGrade20
           distribution { label count }
           mostMissed { questionId statement answered missed missRate } } }`, { quizId })
      .pipe(map((d) => d.quizStats));
  }

  overview(quizIds: number[]): Observable<Pick<QuizStats, 'quizId' | 'attemptCount' | 'averageGrade20'>[]> {
    return this.graphql
      .request<{ quizzesStats: QuizStats[] }>('/api/stats/graphql',
        `query($ids: [ID!]!) { quizzesStats(quizIds: $ids) { quizId attemptCount averageGrade20 } }`, { ids: quizIds })
      .pipe(map((d) => d.quizzesStats));
  }
}

/** ai-service : explication en streaming (SSE). */
@Injectable({ providedIn: 'root' })
export class AiApi {
  private readonly auth = inject(AuthService);

  explain(question: string, context: string): Observable<SseEvent> {
    return streamSse('/api/ai/explain', this.auth.token(), { question, context, language: 'fr' });
  }
}
