import { Component, computed, CUSTOM_ELEMENTS_SCHEMA, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router } from '@angular/router';
import { AttemptApi, CourseApi, QuizApi } from '../../core/api';
import { errorMessage } from '../../core/auth.interceptor';
import { Course, QuizSummary } from '../../core/models';

/**
 * [FRONTEND - page étudiant] Catalogue des quiz PUBLIÉS (le backend ne renvoie jamais les brouillons).
 * Les cartes sont des Web Components <revisia-quiz-card> (Angular Elements) : propriétés DOM en entrée,
 * événement DOM "action" en sortie (d'où CUSTOM_ELEMENTS_SCHEMA).
 */
@Component({
  selector: 'app-catalogue-page',
  imports: [MatFormFieldModule, MatSelectModule, MatInputModule, MatIconModule, MatProgressBarModule],
  schemas: [CUSTOM_ELEMENTS_SCHEMA],
  template: `
    <div class="page-header">
      <div>
        <h1>Quiz disponibles</h1>
        <p>Entraînez-vous sur les quiz validés par vos enseignants. Une seule tentative par quiz.</p>
      </div>
      <div class="row">
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Rechercher</mat-label>
          <input matInput [value]="search()" (input)="search.set($any($event.target).value)" />
          <mat-icon matSuffix>search</mat-icon>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Cours</mat-label>
          <mat-select [value]="courseFilter()" (selectionChange)="courseFilter.set($event.value)">
            <mat-option [value]="0">Tous les cours</mat-option>
            @for (c of courses(); track c.id) { <mat-option [value]="c.id">{{ c.title }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </div>
    </div>

    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (error()) { <p class="empty">{{ error() }}</p> }

    <div class="grid">
      @for (quiz of filtered(); track quiz.id) {
        <revisia-quiz-card
          [quizId]="quiz.id"
          [quizTitle]="quiz.title"
          [subtitle]="courseOf(quiz)?.title ?? ''"
          [difficulty]="quiz.difficulty"
          [questionCount]="quiz.questionCount"
          [coverUrl]="courseOf(quiz)?.coverUrl ?? ''"
          [actionLabel]="done().has(quiz.id) ? 'Voir mon résultat' : 'Commencer'"
          [actionIcon]="done().has(quiz.id) ? 'visibility' : 'play_arrow'"
          (action)="open(quiz.id)" />
      } @empty {
        @if (!loading()) {
          <div class="empty"><mat-icon>search_off</mat-icon><p>Aucun quiz ne correspond.</p></div>
        }
      }
    </div>
  `,
})
export class CataloguePage {
  private readonly quizApi = inject(QuizApi);
  private readonly courseApi = inject(CourseApi);
  private readonly attemptApi = inject(AttemptApi);
  private readonly router = inject(Router);

  protected readonly quizzes = signal<QuizSummary[]>([]);
  protected readonly courses = signal<Course[]>([]);
  protected readonly done = signal(new Set<number>());
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly search = signal('');
  protected readonly courseFilter = signal(0);

  protected readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    return this.quizzes().filter((q) =>
      (!this.courseFilter() || q.courseId === this.courseFilter())
      && (!term || q.title.toLowerCase().includes(term)));
  });

  constructor() {
    forkJoin({ quizzes: this.quizApi.published(), courses: this.courseApi.all(), attempts: this.attemptApi.mine() })
      .subscribe({
        next: ({ quizzes, courses, attempts }) => {
          this.quizzes.set(quizzes);
          this.courses.set(courses);
          this.done.set(new Set(attempts.map((a) => a.quizId)));
          this.loading.set(false);
        },
        error: (e) => {
          this.error.set(errorMessage(e));
          this.loading.set(false);
        },
      });
  }

  protected courseOf(quiz: QuizSummary): Course | undefined {
    return this.courses().find((c) => c.id === quiz.courseId);
  }

  /** Reçoit l'événement DOM du Web Component : event.detail = id du quiz. */
  protected open(quizId: number): void {
    const target = this.done().has(quizId) ? 'result' : 'play';
    this.router.navigate(['/student/quizzes', quizId, target]);
  }
}
