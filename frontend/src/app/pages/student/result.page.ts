import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { AttemptApi } from '../../core/api';
import { errorMessage } from '../../core/auth.interceptor';
import { AttemptResult, CorrectedQuestion } from '../../core/models';
import { StreamingExplanationComponent } from '../../shared/components/streaming-explanation.component';

/** [FRONTEND - page étudiant] Note immédiate + détail des réponses + explication IA en streaming. */
@Component({
  selector: 'app-result-page',
  imports: [MatCardModule, MatIconModule, MatButtonModule, MatProgressBarModule, RouterLink, StreamingExplanationComponent],
  template: `
    @if (result(); as r) {
      <div class="score" [class]="'score ' + level()">
        <div class="grade">{{ r.summary.grade20 }}<small>/20</small></div>
        <div>
          <h1>{{ r.summary.quizTitle }}</h1>
          <p>{{ r.summary.score }} bonne(s) réponse(s) sur {{ r.summary.total }} · {{ message() }}</p>
        </div>
      </div>

      @for (q of r.questions; track q.questionId; let i = $index) {
        <mat-card appearance="outlined" class="question" [class.ok]="q.correct" [class.ko]="!q.correct">
          <mat-card-content>
            <h3>
              <mat-icon>{{ q.correct ? 'check_circle' : 'cancel' }}</mat-icon>
              {{ i + 1 }}. {{ q.statement }}
            </h3>
            <ul>
              @for (c of q.choices; track c.id) {
                <li [class.correct]="c.id === q.correctChoiceId" [class.chosen-wrong]="c.id === q.chosenChoiceId && !q.correct">
                  {{ c.text }}
                  @if (c.id === q.correctChoiceId) { <span class="tag">bonne réponse</span> }
                  @if (c.id === q.chosenChoiceId) { <span class="tag">votre réponse</span> }
                </li>
              }
            </ul>
            @if (q.chosenChoiceId === null) { <p class="muted">Vous n'avez pas répondu à cette question.</p> }
            @if (q.explanation) { <p class="explanation"><mat-icon inline>lightbulb</mat-icon> {{ q.explanation }}</p> }
            @if (!q.correct) {
              <app-streaming-explanation [question]="q.statement" [context]="contextFor(q)" />
            }
          </mat-card-content>
        </mat-card>
      }
      <a mat-stroked-button routerLink="/student/quizzes"><mat-icon>arrow_back</mat-icon> Retour aux quiz</a>
    } @else if (error()) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ error() }}</p></div>
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
  styles: `
    .score { display: flex; align-items: center; gap: 24px; padding: 20px; border-radius: 12px; margin-bottom: 20px; }
    .score h1 { margin: 0; font: var(--mat-sys-title-large); }
    .score p { margin: 4px 0 0; }
    .grade { font-size: 48px; font-weight: 600; line-height: 1; }
    .grade small { font-size: 20px; font-weight: 400; }
    .good { background: #e8f5e9; color: #1b5e20; } .medium { background: #fff8e1; color: #8d6e00; } .bad { background: #ffebee; color: #b71c1c; }
    .question { margin-bottom: 14px; border-left: 4px solid; }
    .question.ok { border-left-color: #43a047; } .question.ko { border-left-color: #e53935; }
    h3 { display: flex; gap: 8px; align-items: flex-start; margin: 4px 0 8px; font-weight: 500; }
    .ok h3 mat-icon { color: #43a047; } .ko h3 mat-icon { color: #e53935; }
    ul { list-style: none; padding: 0; margin: 0 0 8px; }
    li { padding: 6px 10px; border-radius: 6px; margin-bottom: 4px; background: var(--mat-sys-surface-container-low); }
    li.correct { background: #e8f5e9; font-weight: 500; }
    li.chosen-wrong { background: #ffebee; text-decoration: line-through; }
    .tag { font-size: 11px; margin-left: 8px; padding: 1px 6px; border-radius: 8px; background: rgba(0,0,0,.08); text-decoration: none; }
    .explanation { background: #fffde7; padding: 8px 12px; border-radius: 6px; }
  `,
})
export class ResultPage implements OnInit {
  readonly id = input.required<string>();
  private readonly attemptApi = inject(AttemptApi);

  protected readonly result = signal<AttemptResult | null>(null);
  protected readonly error = signal('');

  protected readonly level = computed(() => {
    const g = this.result()?.summary.grade20 ?? 0;
    return g >= 14 ? 'good' : g >= 10 ? 'medium' : 'bad';
  });
  protected readonly message = computed(() =>
    ({ good: 'Excellent travail !', medium: 'Pas mal, revoyez les questions ratées.', bad: 'Courage : les explications vont vous aider.' })[this.level()]);

  ngOnInit(): void {
    this.attemptApi.resultForQuiz(+this.id()).subscribe({
      next: (r) => this.result.set(r),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  /** Contexte donné à l'IA : ce que l'étudiant a répondu, la bonne réponse et l'explication validée. */
  protected contextFor(q: CorrectedQuestion): string {
    const text = (id: number | null) => q.choices.find((c) => c.id === id)?.text ?? 'aucune réponse';
    return `Réponse de l'étudiant : ${text(q.chosenChoiceId)}. Bonne réponse : ${text(q.correctChoiceId)}. `
      + `Explication de l'enseignant : ${q.explanation || 'aucune'}. Explique pourquoi la bonne réponse est correcte `
      + `et pourquoi la réponse de l'étudiant ne l'est pas.`;
  }
}
