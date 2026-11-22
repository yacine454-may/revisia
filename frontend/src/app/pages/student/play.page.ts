import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatRadioModule } from '@angular/material/radio';
import { Router } from '@angular/router';
import { AttemptApi, QuizApi } from '../../core/api';
import { errorMessage } from '../../core/auth.interceptor';
import { DIFFICULTY_LABELS, StudentQuiz } from '../../core/models';

/** [FRONTEND - page étudiant] Passage d'un quiz puis validation de la tentative. */
@Component({
  selector: 'app-play-page',
  imports: [MatCardModule, MatRadioModule, MatButtonModule, MatIconModule, MatProgressBarModule],
  template: `
    @if (quiz(); as q) {
      <div class="page-header">
        <div>
          <h1>{{ q.title }}</h1>
          <p>{{ difficulty() }} · {{ q.questions.length }} questions · une seule tentative</p>
        </div>
      </div>
      <div class="progress">
        <mat-progress-bar mode="determinate" [value]="progress()" />
        <span>{{ answeredCount() }} / {{ q.questions.length }} répondues</span>
      </div>

      @for (question of q.questions; track question.id; let i = $index) {
        <mat-card appearance="outlined" class="question" [class.answered]="answers()[question.id]">
          <mat-card-content>
            <h3>{{ i + 1 }}. {{ question.statement }}</h3>
            @if (question.imageUrl) { <img [src]="question.imageUrl" alt="Illustration de la question" /> }
            <mat-radio-group class="choices" [value]="answers()[question.id]" (change)="choose(question.id, $event.value)"
                             [attr.aria-label]="'Question ' + (i + 1)">
              @for (choice of question.choices; track choice.id) {
                <mat-radio-button [value]="choice.id">{{ choice.text }}</mat-radio-button>
              }
            </mat-radio-group>
          </mat-card-content>
        </mat-card>
      }

      <div class="submit">
        @if (answeredCount() < q.questions.length) {
          <span class="muted"><mat-icon inline>warning</mat-icon> {{ q.questions.length - answeredCount() }} question(s) sans réponse (comptées fausses)</span>
        }
        <button mat-flat-button (click)="submit()" [disabled]="submitting()">
          <mat-icon>send</mat-icon> Valider ma tentative
        </button>
      </div>
    } @else if (error()) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ error() }}</p></div>
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
  styles: `
    .progress { position: sticky; top: 64px; z-index: 5; background: var(--mat-sys-surface); padding: 8px 0;
                display: flex; align-items: center; gap: 12px; }
    .progress mat-progress-bar { flex: 1; }
    .question { margin-bottom: 14px; border-left: 4px solid transparent; }
    .question.answered { border-left-color: var(--mat-sys-primary); }
    h3 { margin: 4px 0 12px; font-weight: 500; }
    img { max-width: 100%; max-height: 220px; border-radius: 6px; margin-bottom: 8px; }
    .choices { display: flex; flex-direction: column; gap: 4px; }
    .submit { display: flex; justify-content: flex-end; align-items: center; gap: 16px; margin-top: 20px; flex-wrap: wrap; }
  `,
})
export class PlayPage implements OnInit {
  /** :id de l'URL (withComponentInputBinding). */
  readonly id = input.required<string>();

  private readonly quizApi = inject(QuizApi);
  private readonly attemptApi = inject(AttemptApi);
  private readonly router = inject(Router);

  protected readonly quiz = signal<StudentQuiz | null>(null);
  protected readonly answers = signal<Record<number, number>>({});
  protected readonly error = signal('');
  protected readonly submitting = signal(false);

  protected readonly answeredCount = computed(() => Object.keys(this.answers()).length);
  protected readonly progress = computed(() => (100 * this.answeredCount()) / (this.quiz()?.questions.length || 1));
  protected readonly difficulty = computed(() => (this.quiz() ? DIFFICULTY_LABELS[this.quiz()!.difficulty] : ''));

  ngOnInit(): void {
    // Une seule tentative : si l'étudiant a déjà passé ce quiz, on l'envoie directement sur son résultat.
    this.attemptApi.resultForQuiz(+this.id()).subscribe({
      next: () => this.router.navigate(['/student/quizzes', this.id(), 'result'], { replaceUrl: true }),
      error: () => this.quizApi.play(+this.id()).subscribe({
        next: (q) => this.quiz.set(q),
        error: (e) => this.error.set(errorMessage(e)),
      }),
    });
  }

  protected choose(questionId: number, choiceId: number): void {
    this.answers.update((a) => ({ ...a, [questionId]: choiceId }));
  }

  protected submit(): void {
    const quiz = this.quiz()!;
    const missing = quiz.questions.length - this.answeredCount();
    if (missing > 0 && !confirm(`${missing} question(s) sans réponse seront comptées fausses. Valider quand même ?`)) return;
    this.submitting.set(true);
    const answers = quiz.questions.map((q) => ({ questionId: q.id, choiceId: this.answers()[q.id] ?? null }));
    this.attemptApi.submit(quiz.id, answers).subscribe({
      next: () => this.router.navigate(['/student/quizzes', quiz.id, 'result']),
      error: (e) => {
        this.error.set(errorMessage(e));
        this.submitting.set(false);
        alert(errorMessage(e));
      },
    });
  }
}
