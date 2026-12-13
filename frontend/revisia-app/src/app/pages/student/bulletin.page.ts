import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api';
import { AuthService } from '../../core/auth';
import { AttemptSummary, mention } from '../../core/models';

const average = (list: AttemptSummary[]) => list.reduce((sum, a) => sum + a.grade20, 0) / (list.length || 1);

/**
 * [FRONTEND - page étudiant] Mon bulletin : toutes les notes de l'étudiant, regroupées par cours (comme les matières
 * d'un bulletin scolaire), avec la moyenne de chaque cours, la moyenne générale et une appréciation. Imprimable.
 * Calculé à partir de trois lectures : mes tentatives (attempt-service) → quiz publiés (quiz-service) → cours (course-service).
 */
// [EXPLICATION] PAGE /student/bulletin : « Mon bulletin » : les notes regroupées par cours, comme des
// matières, avec les moyennes et une appréciation. Imprimable.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-bulletin-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, RouterLink, DatePipe, DecimalPipe],
  template: `
    <header class="page-header">
      <div><h1>Mon bulletin</h1><p>Vos notes à tous les quiz passés, regroupées par cours.</p></div>
      @if (attemptList().length) {
        <button mat-stroked-button class="no-print" (click)="print()"><mat-icon>print</mat-icon> Imprimer / PDF</button>
      }
    </header>
    @if (loading()) { <mat-progress-bar mode="indeterminate" class="no-print" /> }

    @if (attemptList().length) {
      <!-- [EXPLICATION] En-tête du bulletin : nom de l'étudiant, nombre de quiz et moyenne générale avec son appréciation. -->
      <div class="card head">
        @if (user()?.avatarUrl) { <img [src]="user()!.avatarUrl" alt="" /> }
        <div class="spacer">
          <h2>{{ user()?.name }}</h2>
          <p class="muted">{{ user()?.email }}</p>
          <p class="muted small">{{ attemptList().length }} quiz passé(s) · {{ passed() }} validé(s) · {{ groups().length }} cours</p>
        </div>
        <div class="average">
          <span class="muted small">Moyenne générale</span>
          <strong>{{ overall() | number: '1.2-2' }} <small>/ 20</small></strong>
          <span class="chip" [class]="'chip ' + mentionOf(overall()).color">{{ mentionOf(overall()).label }}</span>
        </div>
      </div>

      <!-- [EXPLICATION] Un bloc par cours (une « matière ») avec le tableau de ses notes. -->
      @for (group of groups(); track group.title) {
        <section class="card subject">
          <div class="row subject-head">
            <mat-icon>menu_book</mat-icon>
            <h3 class="spacer">{{ group.title }}</h3>
            <span class="muted small">Moyenne du cours</span>
            <span class="chip" [class]="'chip ' + mentionOf(group.average).color">{{ group.average | number: '1.1-1' }} / 20</span>
          </div>
          <table class="table">
            <tr><th>Quiz</th><th>Date</th><th>Bonnes réponses</th><th>Note / 20</th><th>Résultat</th></tr>
            @for (a of group.attempts; track a.id) {
              <tr>
                <td><a [routerLink]="['/student/quizzes', a.quizId, 'result']"><strong>{{ a.quizTitle }}</strong></a></td>
                <td class="muted">{{ a.submittedAt | date: 'dd/MM/yyyy' }}</td>
                <td>{{ a.score }} / {{ a.total }}</td>
                <td><strong [class.error-text]="a.grade20 < 10">{{ a.grade20 | number: '1.1-1' }}</strong></td>
                <td>@if (a.grade20 >= 10) { <span class="chip ok">Validé</span> } @else { <span class="chip bad">Non validé</span> }</td>
              </tr>
            }
          </table>
        </section>
      }
      <p class="muted small">La moyenne générale est la moyenne de toutes vos notes de quiz (chaque quiz compte autant). Un quiz est validé à partir de 10/20.</p>
    } @else if (!loading()) {
      <div class="empty">
        <mat-icon>assignment</mat-icon><p>Votre bulletin est vide : passez un premier quiz pour obtenir une note.</p>
        <a mat-flat-button routerLink="/student/quizzes">Voir les quiz</a>
      </div>
    }
  `,
  styles: `
    .head { display: flex; align-items: center; gap: 18px; flex-wrap: wrap; margin-bottom: 16px; }
    .head img { width: 64px; height: 64px; border-radius: 50%; }
    .head h2 { font: var(--mat-sys-title-large); font-weight: 700; }
    .average { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; }
    .average strong { font-size: 30px; font-weight: 800; color: var(--mat-sys-primary); }
    .average small { font-size: 16px; font-weight: 500; }
    .subject { margin-bottom: 16px; padding: 14px 10px 8px; break-inside: avoid; }
    .subject-head { padding: 0 8px 6px; }
    .subject .table { table-layout: fixed; }   /* mêmes colonnes d'un cours à l'autre */
    .subject th:first-child { width: 40%; }
    .subject-head mat-icon { color: var(--mat-sys-primary); }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; }
    td a { color: inherit; }
    @media print { .no-print { display: none !important; } }
  `,
})
// [EXPLICATION] LOGIQUE de la page.
export class BulletinPage {
  private readonly api = inject(Api);
  protected readonly user = inject(AuthService).user;
  private readonly attempts = this.api.myAttempts();
  private readonly quizzes = this.api.publishedQuizzes();
  private readonly courses = this.api.allCourses();

  protected readonly loading = computed(() =>
    this.attempts.isLoading() || this.quizzes.isLoading() || this.courses.isLoading());
  protected readonly attemptList = computed(() => (this.attempts.hasValue() ? this.attempts.value() : []));
  protected readonly overall = computed(() => average(this.attemptList()));
  protected readonly passed = computed(() => this.attemptList().filter((a) => a.grade20 >= 10).length);

  /** Une « matière » par cours : ses quiz passés (du plus ancien au plus récent) et sa moyenne. */
  // [EXPLICATION] Regroupe les tentatives par cours et calcule la moyenne de chaque cours.
  protected readonly groups = computed(() => {
    const quizzes = this.quizzes.hasValue() ? this.quizzes.value() : [];
    const courses = this.courses.hasValue() ? this.courses.value() : [];
    const courseOfQuiz = new Map(quizzes.map((q) => [q.id, q.courseId]));
    const titleOf = new Map(courses.map((c) => [c.id, c.title]));
    const byCourse = new Map<string, AttemptSummary[]>();
    for (const a of [...this.attemptList()].sort((x, y) => x.submittedAt.localeCompare(y.submittedAt))) {
      const title = titleOf.get(courseOfQuiz.get(a.quizId) ?? -1) ?? 'Autres quiz';
      byCourse.set(title, [...(byCourse.get(title) ?? []), a]);
    }
    return [...byCourse].map(([title, attempts]) => ({ title, attempts, average: average(attempts) }))
      .sort((x, y) => x.title.localeCompare(y.title));
  });

  protected readonly mentionOf = mention;

  // [EXPLICATION] Bouton Imprimer : ouvre l'impression du navigateur (on peut enregistrer en PDF).
  protected print(): void {
    window.print();
  }
}
