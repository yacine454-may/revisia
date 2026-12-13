import { Component, computed, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { Api, errorMessage } from '../../core/api';
import { DIFFICULTY_LABELS, Question, QuestionInput, TeacherQuiz } from '../../core/models';
import { QuestionEditorComponent } from '../../shared/components/question-editor.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

/**
 * [FRONTEND - page enseignant] Relecture d'un brouillon (GraphQL) : corriger, supprimer, ajouter des questions,
 * puis PUBLIER. C'est ici que s'applique « l'IA propose, l'enseignant décide ».
 */
// [EXPLICATION] PAGE /teacher/quizzes/:id/review : RELECTURE d'un brouillon. L'enseignant corrige, supprime
// ou ajoute des questions, puis PUBLIE. C'est ici que « l'IA propose, l'enseignant décide ». Les données
// passent par GraphQL.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-review-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, RouterLink, QuestionEditorComponent, StatusBadgeComponent],
  template: `
    <a mat-button routerLink="/teacher/quizzes" class="back"><mat-icon>arrow_back</mat-icon> Mes quiz</a>
    @if (quiz.hasValue()) {
      @let q = quiz.value();
      <header class="page-header">
        <div class="title">
          <!-- [EXPLICATION] Le titre du quiz, modifiable tant que c'est un brouillon (renameQuiz). -->
          <input class="title-input" [value]="q.title" [readonly]="!editable()" (change)="rename($any($event.target).value)"
                 aria-label="Titre du quiz" />
          <div class="row">
            <app-status-badge [status]="q.status" />
            <span class="chip">{{ labels[q.difficulty] }}</span>
            <span class="chip">{{ q.questions.length }} questions</span>
            <span class="chip primary"><mat-icon>auto_awesome</mat-icon>{{ aiCount() }} proposée(s) par l'IA</span>
          </div>
        </div>
        @if (editable()) {
          <!-- [EXPLICATION] Bouton « Publier » : le quiz devient visible par les étudiants et n'est plus modifiable. -->
          <button mat-flat-button (click)="publish(q)" [disabled]="!q.questions.length || busy()">
            <mat-icon>publish</mat-icon> Publier pour les étudiants
          </button>
        }
      </header>

      <p class="notice">
        @if (editable()) {
          <mat-icon>info</mat-icon> Vérifiez chaque question proposée par l'IA : énoncé, bonne réponse et explication.
        } @else {
          <mat-icon>lock</mat-icon> Ce quiz n'est plus un brouillon : il ne peut plus être modifié.
        }
      </p>
      @if (busy()) { <mat-progress-bar mode="indeterminate" /> }

      <div class="stack">
        <!-- [EXPLICATION] Un éditeur par question (composant shared/components/question-editor). Il émet save, remove et imageSelected ; la page appelle alors l'API. -->
        @for (question of q.questions; track question.id; let i = $index) {
          <app-question-editor [question]="question" [index]="i + 1" [readonly]="!editable()"
            (save)="update(question, $event)" (remove)="removeQuestion(question)" (imageSelected)="uploadImage(question, $event)" />
        }
        @if (editable()) {
          <h2 class="section-title">Ajouter une question</h2>
          <!-- [EXPLICATION] Éditeur vide en bas de page, pour AJOUTER une question écrite par l'enseignant. -->
          <app-question-editor (save)="add(q, $event)" />
        }
      </div>
    } @else if (quiz.error(); as error) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ message(error) }}</p></div>
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
  styles: `
    .back { margin: -12px 0 12px -12px; }
    .title { flex: 1; display: flex; flex-direction: column; gap: 10px; }
    .title-input { width: 100%; max-width: 680px; padding: 6px 10px; margin-left: -10px; border: 1px solid transparent; border-radius: 10px;
                   background: none; color: inherit; font: var(--mat-sys-headline-medium); font-weight: 700; }
    .title-input:not([readonly]):hover, .title-input:focus { border-color: var(--mat-sys-outline-variant); outline: 0; }
    .notice { display: flex; align-items: center; gap: 10px; padding: 12px 16px; margin-bottom: 20px; border-radius: 14px;
              background: var(--info-bg); color: var(--info); }
  `,
})
// [EXPLICATION] LOGIQUE de la page.
export class ReviewPage {
  readonly id = input.required<string>();

  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);
  private readonly router = inject(Router);

  // [EXPLICATION] Le brouillon complet (questions + bonnes réponses), lu en GraphQL dans quiz-service.
  protected readonly quiz = this.api.quizToReview(this.id);
  protected readonly labels = DIFFICULTY_LABELS;
  protected readonly message = errorMessage;
  protected readonly busy = signal(false);
  // [EXPLICATION] Modifiable seulement si le quiz est encore un brouillon (DRAFT).
  protected readonly editable = computed(() => this.quiz.hasValue() && this.quiz.value().status === 'DRAFT');
  protected readonly aiCount = computed(() => (this.quiz.hasValue() ? this.quiz.value().questions.filter((q) => q.aiGenerated).length : 0));

  // [EXPLICATION] Enregistre une question modifiée (mutation GraphQL updateQuestion).
  protected update(question: Question, input: QuestionInput): void {
    this.call(this.api.updateQuestion(question.id, input), (saved) => {
      this.setQuestions((list) => list.map((q) => (q.id === saved.id ? saved : q)));
      this.toast('Question enregistrée.');
    });
  }

  protected add(quiz: TeacherQuiz, input: QuestionInput): void {
    this.call(this.api.addQuestion(quiz.id, input), (created) => {
      this.setQuestions((list) => [...list, created]);
      this.toast('Question ajoutée.');
    });
  }

  protected removeQuestion(question: Question): void {
    if (!confirm('Supprimer cette question ?')) return;
    this.call(this.api.deleteQuestion(question.id), () => this.setQuestions((list) => list.filter((q) => q.id !== question.id)));
  }

  protected uploadImage(question: Question, file: File): void {
    this.call(this.api.uploadQuestionImage(question.id, file), (saved) =>
      this.setQuestions((list) => list.map((q) => (q.id === saved.id ? saved : q))));
  }

  protected rename(title: string): void {
    if (title.trim()) this.call(this.api.renameQuiz(this.id(), title), (t) => this.quiz.update((q) => q && { ...q, title: t }));
  }

  // [EXPLICATION] Publie le quiz après confirmation (POST /api/quizzes/{id}/publish).
  protected publish(quiz: TeacherQuiz): void {
    if (!confirm('Publier ce quiz ? Il deviendra visible par tous les étudiants et ne sera plus modifiable.')) return;
    this.call(this.api.publishQuiz(quiz.id), () => {
      this.toast('Quiz publié : les étudiants peuvent maintenant le passer.');
      this.router.navigateByUrl('/teacher/quizzes');
    });
  }

  /** Mise à jour locale des questions, avec la version renvoyée par le serveur. */
  private setQuestions(change: (list: Question[]) => Question[]): void {
    this.quiz.update((q) => q && { ...q, questions: change(q.questions) });
  }

  /** Barre de chargement + message d'erreur pour tous les appels. */
  // [EXPLICATION] Outil commun : barre de chargement, appel au backend, message d'erreur si besoin.
  private call<T>(request: Observable<T>, onSuccess: (value: T) => void): void {
    this.busy.set(true);
    request.subscribe({
      next: (value) => { onSuccess(value); this.busy.set(false); },
      error: (e) => { this.toast(errorMessage(e)); this.busy.set(false); },
    });
  }

  private toast(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 4000 });
  }
}
