import { Component, computed, CUSTOM_ELEMENTS_SCHEMA, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router } from '@angular/router';
import { Api, errorMessage } from '../../core/api';

/**
 * [FRONTEND - page étudiant] Catalogue des quiz PUBLIÉS (le backend ne renvoie jamais les brouillons).
 * Les cartes sont le Web Component <revisia-quiz-card> (Angular Elements), d'où CUSTOM_ELEMENTS_SCHEMA.
 */
@Component({
  selector: 'app-catalogue-page',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatIconModule, MatProgressBarModule],
  schemas: [CUSTOM_ELEMENTS_SCHEMA],
  template: `
    <header class="page-header">
      <div>
        <h1>Quiz disponibles</h1>
        <p>Entraînez-vous sur les quiz validés par vos enseignants. Une seule tentative par quiz.</p>
      </div>
      <div class="row">
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-icon matPrefix>search</mat-icon>
          <input matInput placeholder="Rechercher un quiz" [(ngModel)]="search" />
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-select [(value)]="courseId">
            <mat-option [value]="0">Tous les cours</mat-option>
            @for (course of courseList(); track course.id) { <mat-option [value]="course.id">{{ course.title }}</mat-option> }
          </mat-select>
        </mat-form-field>
      </div>
    </header>

    @if (quizzes.isLoading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (quizzes.error(); as error) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ message(error) }}</p></div>
    } @else {
      <div class="grid">
        @for (quiz of filtered(); track quiz.id) {
          <revisia-quiz-card
            [quizId]="quiz.id" [quizTitle]="quiz.title" [difficulty]="quiz.difficulty" [questionCount]="quiz.questionCount"
            [subtitle]="courseOf(quiz.courseId)?.title ?? ''" [coverUrl]="courseOf(quiz.courseId)?.coverUrl ?? ''"
            [done]="done().has(quiz.id)" (action)="open(quiz.id)" />
        } @empty {
          @if (!quizzes.isLoading()) { <div class="empty"><mat-icon>search_off</mat-icon><p>Aucun quiz ne correspond.</p></div> }
        }
      </div>
    }
  `,
})
export class CataloguePage {
  private readonly router = inject(Router);
  private readonly api = inject(Api);

  // Trois microservices interrogés en parallèle.
  protected readonly quizzes = this.api.publishedQuizzes();
  private readonly courses = this.api.allCourses();
  private readonly attempts = this.api.myAttempts();
  protected readonly courseList = computed(() => (this.courses.hasValue() ? this.courses.value() : []));

  protected readonly search = signal('');
  protected readonly courseId = signal(0);
  protected readonly message = errorMessage;

  /** Filtré à chaque frappe, sans appel réseau. */
  protected readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    return (this.quizzes.hasValue() ? this.quizzes.value() : [])
      .filter((q) => (!this.courseId() || q.courseId === this.courseId()) && q.title.toLowerCase().includes(term));
  });

  /** Ids des quiz déjà passés. */
  protected readonly done = computed(() => new Set(this.attempts.hasValue() ? this.attempts.value().map((a) => a.quizId) : []));

  protected courseOf(id: number) {
    return this.courseList().find((c) => c.id === id);
  }

  protected open(quizId: number): void {
    this.router.navigate(['/student/quizzes', quizId, this.done().has(quizId) ? 'result' : 'play']);
  }
}
