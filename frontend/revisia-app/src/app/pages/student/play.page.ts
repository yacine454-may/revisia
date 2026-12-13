import { Component, computed, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { Api, errorMessage } from '../../core/api';
import { DIFFICULTY_LABELS, StudentQuiz } from '../../core/models';

/** [FRONTEND - page étudiant] Passage d'un quiz puis envoi de la tentative (correction immédiate). */
// [EXPLICATION] PAGE /student/quizzes/:id/play : l'étudiant PASSE le quiz. Il voit les questions SANS les
// bonnes réponses, coche ses réponses puis valide.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-play-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule],
  template: `
    @if (quiz.hasValue()) {
      @let q = quiz.value();
      <header class="page-header">
        <div>
          <span class="chip primary">{{ labels[q.difficulty] }}</span>
          <h1>{{ q.title }}</h1>
          <p>{{ q.questions.length }} questions · une seule tentative</p>
        </div>
      </header>

      <!-- [EXPLICATION] Barre de progression : nombre de questions répondues sur le total. -->
      <div class="progress card">
        <strong>{{ answeredCount() }} / {{ q.questions.length }}</strong>
        <mat-progress-bar mode="determinate" [value]="(100 * answeredCount()) / q.questions.length" />
      </div>

      <!-- [EXPLICATION] Une carte par question. Pour changer l'ordre des questions (les mélanger), c'est la liste utilisée ici qu'il faut changer. -->
      @for (question of q.questions; track question.id; let i = $index) {
        <section class="card question">
          <span class="muted small">Question {{ i + 1 }}</span>
          <h3>{{ question.statement }}</h3>
          @if (question.type === 'MULTIPLE_CHOICE') { <p class="chip info multi"><mat-icon>checklist</mat-icon> Plusieurs réponses possibles</p> }
          @if (question.imageUrl) { <img [src]="question.imageUrl" alt="Illustration de la question" /> }
          <div class="choices">
            <!-- [EXPLICATION] Un bouton par réponse possible (A, B, C, D). Clic -> choose(). -->
            @for (choice of question.choices; track choice.id; let j = $index) {
              <button type="button" class="choice" [class.selected]="isChosen(question.id, choice.id)"
                      (click)="choose(question, choice.id)">
                <span class="letter">{{ letters[j] }}</span>{{ choice.text }}
              </button>
            }
          </div>
        </section>
      }

      <!-- [EXPLICATION] Bas de page : bouton « Valider ma tentative » -> submit(). -->
      <footer class="row">
        @if (answeredCount() < q.questions.length) {
          <span class="muted"><mat-icon inline>info</mat-icon> Les questions sans réponse comptent comme fausses.</span>
        }
        <span class="spacer"></span>
        <button mat-flat-button (click)="submit(q)" [disabled]="submitting()"><mat-icon>send</mat-icon> Valider ma tentative</button>
      </footer>
    } @else if (quiz.error(); as error) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ message(error) }}</p></div>
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
  styles: `
    h1 { margin-top: 10px; }
    .progress { position: sticky; top: 12px; z-index: 5; display: flex; align-items: center; gap: 16px; padding: 14px 20px; margin-bottom: 20px; }
    .progress mat-progress-bar { flex: 1; }
    .question { margin-bottom: 16px; }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; margin: 4px 0 14px; }
    img { max-height: 240px; border-radius: 12px; margin-bottom: 12px; }
    .choices { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 10px; }
    .choice { display: flex; align-items: center; gap: 12px; padding: 12px 14px; text-align: left; cursor: pointer;
              border: 1.5px solid var(--mat-sys-outline-variant); border-radius: 14px; background: none; color: inherit; font: inherit; }
    .choice:hover { border-color: var(--mat-sys-primary); }
    .choice.selected { border-color: var(--mat-sys-primary); background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .letter { flex: none; display: grid; place-items: center; width: 30px; height: 30px; border-radius: 9px; font-weight: 700;
              background: var(--mat-sys-surface-container-high); }
    .selected .letter { background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); }
    footer { margin-top: 24px; }
    .multi { margin: -6px 0 12px; }
  `,
})
// [EXPLICATION] LOGIQUE de la page.
export class PlayPage {
  /** :id de l'URL (withComponentInputBinding). */
  // [EXPLICATION] L'id du quiz, pris dans l'adresse (/student/quizzes/:id/play).
  readonly id = input.required<string>();

  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);

  // [EXPLICATION] Le quiz à passer, lu dans quiz-service (GET /api/quizzes/{id}/play). Il ne contient pas les
  // bonnes réponses.
  protected readonly quiz = this.api.quizToPlay(this.id);
  protected readonly labels = DIFFICULTY_LABELS;
  protected readonly letters = 'ABCDEF';
  protected readonly message = errorMessage;

  /** Réponses choisies : id de question → ids des réponses cochées. */
  // [EXPLICATION] Les réponses cochées : pour chaque id de question, la liste des ids de réponses choisies.
  protected readonly answers = signal<Record<number, number[]>>({});
  protected readonly answeredCount = computed(() => Object.values(this.answers()).filter((ids) => ids.length).length);
  protected readonly submitting = signal(false);

  protected isChosen(questionId: number, choiceId: number): boolean {
    return this.answers()[questionId]?.includes(choiceId) ?? false;
  }

  /** Plusieurs bonnes réponses : on coche / décoche ; sinon la réponse choisie remplace la précédente. */
  // [EXPLICATION] Clic sur une réponse : une seule réponse possible, ou plusieurs pour les questions à choix
  // multiples.
  protected choose(question: StudentQuiz['questions'][number], choiceId: number): void {
    const current = this.answers()[question.id] ?? [];
    const next = question.type !== 'MULTIPLE_CHOICE' ? [choiceId]
      : current.includes(choiceId) ? current.filter((id) => id !== choiceId) : [...current, choiceId];
    this.answers.update((a) => ({ ...a, [question.id]: next }));
  }

  // [EXPLICATION] Envoie les réponses à attempt-service (POST /api/attempts). C'est le BACKEND qui corrige,
  // puis on va à la page de résultat.
  protected submit(quiz: StudentQuiz): void {
    this.submitting.set(true);
    const answers = quiz.questions.map((q) => ({ questionId: q.id, choiceIds: this.answers()[q.id] ?? [] }));
    this.api.submitAttempt(quiz.id, answers).subscribe({
      next: () => this.router.navigate(['/student/quizzes', quiz.id, 'result']),
      error: (e) => {
        this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }); // ex. « Vous avez déjà passé ce quiz »
        this.submitting.set(false);
      },
    });
  }
}
