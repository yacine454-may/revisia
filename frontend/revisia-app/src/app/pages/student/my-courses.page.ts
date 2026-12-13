import { DecimalPipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api';

/**
 * [FRONTEND - page étudiant] Mes cours : les cours sur lesquels l'étudiant a déjà passé au moins un quiz,
 * avec sa moyenne, ses résultats et l'accès au PDF pour réviser.
 * Calculé à partir de trois lectures : mes tentatives (quizId) → quiz publiés (courseId) → cours.
 */
// [EXPLICATION] PAGE /student/courses : « Mes cours » : les cours sur lesquels l'étudiant a passé des quiz,
// avec sa moyenne et un bouton pour relire le PDF.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-my-courses-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, RouterLink, DecimalPipe],
  template: `
    <header class="page-header">
      <div><h1>Mes cours</h1><p>Les cours sur lesquels vous avez passé des quiz, pour réviser là où c'est utile.</p></div>
    </header>
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }

    <div class="grid">
      <!-- [EXPLICATION] Une carte par cours : image, moyenne, liste des quiz passés et bouton « Revoir le cours ». -->
      @for (item of myCourses(); track item.course.id) {
        <article class="card course">
          <div class="cover" [style.background-image]="item.course.coverUrl ? 'url(' + item.course.coverUrl + ')' : null">
            <span class="chip" [class.ok]="item.average >= 14" [class.warn]="item.average >= 10 && item.average < 14"
                  [class.bad]="item.average < 10">{{ item.average | number: '1.1-1' }}/20</span>
          </div>
          <div class="body">
            <h3>{{ item.course.title }}</h3>
            @if (item.course.description) { <p class="muted small">{{ item.course.description }}</p> }
            <ul>
              @for (a of item.attempts; track a.id) {
                <li>
                  <a [routerLink]="['/student/quizzes', a.quizId, 'result']">{{ a.quizTitle }}</a>
                  <strong>{{ a.grade20 }}/20</strong>
                </li>
              }
            </ul>
          </div>
          <div class="row actions">
            <button mat-stroked-button (click)="api.openPdf(item.course)"><mat-icon>picture_as_pdf</mat-icon> Revoir le cours</button>
          </div>
        </article>
      } @empty {
        @if (!loading()) {
          <div class="empty">
            <mat-icon>menu_book</mat-icon><p>Vous n'avez encore passé aucun quiz : vos cours apparaîtront ici.</p>
            <a mat-flat-button routerLink="/student/quizzes">Voir les quiz</a>
          </div>
        }
      }
    </div>
  `,
  styles: `
    .course { padding: 0; overflow: hidden; display: flex; flex-direction: column; }
    .cover { position: relative; height: 120px; background: var(--gradient) center / cover no-repeat; }
    .cover .chip { position: absolute; top: 12px; right: 12px; }
    .body { flex: 1; padding: 16px 18px 8px; display: flex; flex-direction: column; gap: 8px; }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; }
    ul { list-style: none; padding: 0; margin: 4px 0 0; display: flex; flex-direction: column; gap: 6px; }
    li { display: flex; justify-content: space-between; gap: 10px; padding: 8px 12px; border-radius: 10px;
         background: var(--mat-sys-surface-container); font: var(--mat-sys-body-medium); }
    li a { color: inherit; }
    .actions { padding: 8px 18px 18px; }
  `,
})
// [EXPLICATION] LOGIQUE de la page : 3 lectures (mes tentatives, les quiz publiés, les cours) combinées dans
// myCourses.
export class MyCoursesPage {
  protected readonly api = inject(Api);
  private readonly attempts = this.api.myAttempts();
  private readonly quizzes = this.api.publishedQuizzes();
  private readonly courses = this.api.allCourses();

  protected readonly loading = computed(() =>
    this.attempts.isLoading() || this.quizzes.isLoading() || this.courses.isLoading());

  /** Cours ayant au moins une tentative de l'étudiant, avec la moyenne de ses notes. */
  // [EXPLICATION] Pour chaque cours : les tentatives de l'étudiant sur ses quiz et leur moyenne. Les cours
  // sans tentative sont retirés.
  protected readonly myCourses = computed(() => {
    const attempts = this.attempts.hasValue() ? this.attempts.value() : [];
    const quizzes = this.quizzes.hasValue() ? this.quizzes.value() : [];
    const courses = this.courses.hasValue() ? this.courses.value() : [];
    const courseOfQuiz = new Map(quizzes.map((q) => [q.id, q.courseId]));
    return courses
      .map((course) => {
        const done = attempts.filter((a) => courseOfQuiz.get(a.quizId) === course.id);
        const average = done.reduce((sum, a) => sum + a.grade20, 0) / (done.length || 1);
        return { course, attempts: done, average };
      })
      .filter((item) => item.attempts.length > 0);
  });
}
