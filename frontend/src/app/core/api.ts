import { HttpClient, HttpErrorResponse, httpResource } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { AuthService } from './auth';
import {
  AttemptResult, AttemptSummary, AuthResponse, Course, Difficulty, Question, QuestionInput, QuizStats, QuizSummary,
  Role, StudentBulletin, StudentQuiz, TeacherQuiz, User,
} from './models';
import { streamSse } from './sse';

/**
 * [FRONTEND] Tout l'accès au backend, dans un seul service. Tout passe par la gateway
 * (/api et /graphql sont relayés vers :8080 par proxy.conf.json).
 *
 * - LECTURES = `httpResource` : un signal qui contient la réponse, avec isLoading(), error(), reload().
 *   À créer comme champ d'un composant : la requête est refaite quand les signaux utilisés changent.
 * - ACTIONS (POST, PUT, DELETE) = Observable : rien ne part tant qu'on n'appelle pas subscribe().
 */
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  // ---------- user-service ----------
  uploadAvatar(file: File): Observable<User> {
    return this.http.put<User>('/api/users/me/avatar', formData({ file }));
  }

  /** Nom et e-mail. Le backend renvoie un nouveau JWT (le nom y figure). */
  updateProfile(name: string, email: string): Observable<AuthResponse> {
    return this.http.put<AuthResponse>('/api/users/me', { name, email });
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.put<void>('/api/users/me/password', { currentPassword, newPassword });
  }

  /** Supprimer son compte : le mot de passe est redemandé. */
  deleteAccount(password: string): Observable<void> {
    return this.http.delete<void>('/api/users/me', { body: { password } });
  }

  /** Noms et avatars de plusieurs utilisateurs (bulletins). Pas de requête tant que la liste est vide. */
  usersByIds(ids: () => number[]) {
    return httpResource<User[]>(() => (ids().length ? { url: '/api/users', params: { ids: ids().join(',') } } : undefined),
      { defaultValue: [] });
  }

  // ---------- user-service : administration ----------
  adminUsers() {
    return httpResource<User[]>(() => '/api/admin/users', { defaultValue: [] });
  }

  /** Donner l'accord à un compte enseignant en attente. */
  approveUser(id: number): Observable<User> {
    return this.http.put<User>(`/api/admin/users/${id}/approve`, {});
  }

  changeRole(id: number, role: Role): Observable<User> {
    return this.http.put<User>(`/api/admin/users/${id}/role`, { role });
  }

  resetPassword(id: number, newPassword: string): Observable<void> {
    return this.http.put<void>(`/api/admin/users/${id}/password`, { newPassword });
  }

  deleteUser(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/users/${id}`);
  }

  // ---------- course-service ----------
  allCourses() {
    return httpResource<Course[]>(() => '/api/courses', { defaultValue: [] });
  }

  myCourses() {
    return httpResource<Course[]>(() => '/api/courses/mine', { defaultValue: [] });
  }

  createCourse(title: string, description: string, pdf: File, cover: File | null): Observable<Course> {
    return this.http.post<Course>('/api/courses', formData({ title, description, pdf, cover }));
  }

  updateCourse(id: number, title: string, description: string): Observable<Course> {
    return this.http.put<Course>(`/api/courses/${id}`, { title, description });
  }

  updateCover(id: number, file: File): Observable<Course> {
    return this.http.put<Course>(`/api/courses/${id}/cover`, formData({ file }));
  }

  /** Refusé (409) si des quiz ont été créés à partir de ce cours. */
  deleteCourse(id: number): Observable<void> {
    return this.http.delete<void>(`/api/courses/${id}`);
  }

  /** Le PDF est protégé par le JWT : on le télécharge avec l'en-tête, puis on l'ouvre dans un onglet. */
  openPdf(course: Course): void {
    const tab = window.open('', '_blank'); // ouvert tout de suite, sinon le navigateur le bloque
    fetch(course.pdfUrl, { headers: { Authorization: `Bearer ${this.auth.token()}` } })
      .then((response) => response.blob())
      .then((blob) => tab && (tab.location.href = URL.createObjectURL(blob)));
  }

  // ---------- quiz-service (REST) ----------
  myQuizzes() {
    return httpResource<QuizSummary[]>(() => '/api/quizzes/mine', { defaultValue: [] });
  }

  publishedQuizzes() {
    return httpResource<QuizSummary[]>(() => '/api/quizzes/published', { defaultValue: [] });
  }

  /** Quiz à passer : SANS les bonnes réponses. */
  quizToPlay(id: () => string) {
    return httpResource<StudentQuiz>(() => `/api/quizzes/${id()}/play`);
  }

  /** Réponse immédiate (202) : l'IA travaille en arrière-plan, le résultat arrive par SSE. */
  generateQuiz(courseId: number, questionCount: number, difficulty: Difficulty): Observable<QuizSummary> {
    return this.http.post<QuizSummary>('/api/quizzes', { courseId, questionCount, difficulty });
  }

  publishQuiz(id: string): Observable<QuizSummary> {
    return this.http.post<QuizSummary>(`/api/quizzes/${id}/publish`, {});
  }

  retryQuiz(id: number): Observable<QuizSummary> {
    return this.http.post<QuizSummary>(`/api/quizzes/${id}/retry`, {});
  }

  deleteQuiz(id: number): Observable<void> {
    return this.http.delete<void>(`/api/quizzes/${id}`);
  }

  uploadQuestionImage(questionId: string, file: File): Observable<Question> {
    return this.http
      .post<Question>(`/api/quizzes/questions/${questionId}/image`, formData({ file }))
      .pipe(map((q) => ({ ...q, id: String(q.id) })));
  }

  /** SSE : notifications « brouillon prêt / échec » de l'enseignant connecté. */
  quizEvents() {
    return streamSse('/api/quizzes/events', this.auth.token());
  }

  // ---------- quiz-service (GraphQL : relecture) ----------
  quizToReview(id: () => string) {
    return graphqlResource<TeacherQuiz>('/graphql',
      `query($id: ID!) { quiz(id: $id) { id title difficulty status questions { ${QUESTION_FIELDS} } } }`,
      () => ({ id: id() }), (data) => data.quiz);
  }

  updateQuestion(id: string, input: QuestionInput): Observable<Question> {
    return this.graphql('/graphql',
      `mutation($id: ID!, $input: QuestionInput!) { updateQuestion(id: $id, input: $input) { ${QUESTION_FIELDS} } }`,
      { id, input }, (data) => data.updateQuestion);
  }

  addQuestion(quizId: string, input: QuestionInput): Observable<Question> {
    return this.graphql('/graphql',
      `mutation($quizId: ID!, $input: QuestionInput!) { addQuestion(quizId: $quizId, input: $input) { ${QUESTION_FIELDS} } }`,
      { quizId, input }, (data) => data.addQuestion);
  }

  deleteQuestion(id: string): Observable<boolean> {
    return this.graphql('/graphql', `mutation($id: ID!) { deleteQuestion(id: $id) }`, { id }, (data) => data.deleteQuestion);
  }

  renameQuiz(id: string, title: string): Observable<string> {
    return this.graphql('/graphql', `mutation($id: ID!, $title: String!) { renameQuiz(id: $id, title: $title) { title } }`,
      { id, title }, (data) => data.renameQuiz.title);
  }

  // ---------- attempt-service ----------
  myAttempts() {
    return httpResource<AttemptSummary[]>(() => '/api/attempts/mine', { defaultValue: [] });
  }

  myResult(quizId: () => string) {
    return httpResource<AttemptResult>(() => `/api/attempts/quiz/${quizId()}`);
  }

  /** choiceIds : les réponses cochées (plusieurs pour une question à plusieurs bonnes réponses). */
  submitAttempt(quizId: number, answers: { questionId: number; choiceIds: number[] }[]): Observable<AttemptResult> {
    return this.http.post<AttemptResult>('/api/attempts', { quizId, answers });
  }

  /** Statistiques détaillées d'un quiz (GraphQL). Pas de requête tant que quizId() est null. */
  quizStats(quizId: () => number | null) {
    return graphqlResource<QuizStats>('/api/stats/graphql',
      `query($quizId: ID!) { quizStats(quizId: $quizId) { quizId attemptCount averageGrade20 bestGrade20 worstGrade20
         distribution { label count } mostMissed { questionId statement answered missed missRate } } }`,
      () => (quizId() ? { quizId: quizId() } : undefined), (data) => data.quizStats);
  }

  /** Vue d'ensemble : seulement 3 champs pour plusieurs quiz d'un coup (l'intérêt de GraphQL). */
  statsOverview(quizIds: () => number[]) {
    return graphqlResource<QuizStats[]>('/api/stats/graphql',
      `query($ids: [ID!]!) { quizzesStats(quizIds: $ids) { quizId attemptCount averageGrade20 } }`,
      () => (quizIds().length ? { ids: quizIds() } : undefined), (data) => data.quizzesStats);
  }

  /** Bulletins : notes de chaque étudiant aux quiz donnés (GraphQL). */
  bulletins(quizIds: () => number[]) {
    return graphqlResource<StudentBulletin[]>('/api/stats/graphql',
      `query($ids: [ID!]!) { bulletins(quizIds: $ids) { studentId average quizCount
         grades { quizId quizTitle score total grade20 submittedAt } } }`,
      () => (quizIds().length ? { ids: quizIds() } : undefined), (data) => data.bulletins);
  }

  // ---------- ai-service ----------
  /** SSE : explication de l'IA, mot après mot. */
  explain(question: string, context: string) {
    return streamSse('/api/ai/explain', this.auth.token(), { question, context, language: 'fr' });
  }

  /** Une requête GraphQL est un simple POST { query, variables }. */
  private graphql<T>(url: string, query: string, variables: object, pick: (data: any) => T): Observable<T> {
    return this.http.post(url, { query, variables }).pipe(map((response) => pick(graphqlData(response))));
  }
}

const QUESTION_FIELDS = 'id type statement explanation imageUrl aiGenerated choices { id text correct }';

/** Lecture GraphQL sous forme de httpResource. `variables` undefined = pas de requête. */
function graphqlResource<T>(url: string, query: string, variables: () => object | undefined, pick: (data: any) => T) {
  return httpResource<T>(() => {
    const vars = variables();
    return vars && { url, method: 'POST', body: { query, variables: vars } };
  }, { parse: (response) => pick(graphqlData(response)) });
}

/** GraphQL répond 200 même en cas d'erreur métier : on la transforme en vraie erreur. */
function graphqlData(response: any): any {
  if (response.errors?.length) throw new Error(response.errors[0].message);
  return response.data;
}

/** Corps multipart pour l'envoi de fichiers (les valeurs null sont ignorées). */
function formData(fields: Record<string, string | Blob | null>): FormData {
  const form = new FormData();
  for (const [key, value] of Object.entries(fields)) if (value !== null) form.append(key, value);
  return form;
}

/** Message lisible à partir d'une erreur (le backend renvoie un ProblemDetail avec "detail"). */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) return 'Serveur injoignable. Les services sont-ils démarrés ?';
    return error.error?.detail ?? `Erreur ${error.status}`;
  }
  return error instanceof Error ? error.message : 'Erreur inattendue';
}
