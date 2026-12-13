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
// [EXPLICATION] PAGE /student/quizzes : le catalogue « Quiz disponibles » de l'étudiant : une carte par quiz
// publié, avec une recherche et un filtre par cours.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-catalogue-page',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatIconModule, MatProgressBarModule],
  schemas: [CUSTOM_ELEMENTS_SCHEMA],
  template: `
    <!-- [EXPLICATION] Haut de la page : titre, barre de recherche ([(ngModel)]="search") et liste déroulante des cours ([(value)]="courseId"). -->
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

    <!-- [EXPLICATION] Barre de chargement pendant que la liste des quiz arrive du backend. -->
    @if (quizzes.isLoading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (quizzes.error(); as error) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ message(error) }}</p></div>
    } @else {
      <!-- [EXPLICATION] La GRILLE qui range toutes les cartes. -->
      <div class="grid">
        <!-- [EXPLICATION] Une carte <revisia-quiz-card> par quiz de la liste filtrée. Les [crochets] passent des valeurs à la carte ; (action) = clic sur son bouton. Pour changer l'INTÉRIEUR d'une carte : shared/components/quiz-card.component.ts. -->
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
// [EXPLICATION] LOGIQUE de la page.
export class CataloguePage {
  private readonly router = inject(Router);
  private readonly api = inject(Api);

  // Trois microservices interrogés en parallèle.
  // [EXPLICATION] 3 lectures au backend : les quiz publiés (quiz-service), les cours (course-service, pour le
  // titre et l'image) et mes tentatives (attempt-service, pour savoir quels quiz sont déjà faits).
  protected readonly quizzes = this.api.publishedQuizzes();
  private readonly courses = this.api.allCourses();
  private readonly attempts = this.api.myAttempts();
  protected readonly courseList = computed(() => (this.courses.hasValue() ? this.courses.value() : []));

  protected readonly search = signal('');
  protected readonly courseId = signal(0);
  protected readonly message = errorMessage;

  /** Filtré à chaque frappe, sans appel réseau. */
  // [EXPLICATION] La liste affichée : filtrée par le cours choisi et par le texte de la recherche. computed =
  // recalculée toute seule à chaque lettre tapée, sans rappeler le backend.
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

  // [EXPLICATION] Clic sur une carte : quiz déjà passé -> page de résultat ; sinon -> page pour le passer
  // (play).
  protected open(quizId: number): void {
    this.router.navigate(['/student/quizzes', quizId, this.done().has(quizId) ? 'result' : 'play']);
  }
}
