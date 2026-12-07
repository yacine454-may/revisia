import { Component, inject, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { Api, errorMessage } from '../../core/api';
import { CorrectedQuestion } from '../../core/models';
import { StreamingExplanationComponent } from '../../shared/components/streaming-explanation.component';

const LEVELS = {
  ok: 'Excellent travail !',
  warn: 'Pas mal, revoyez les questions ratées.',
  bad: 'Courage : les explications vont vous aider.',
};

/** [FRONTEND - page étudiant] Note sur 20, correction détaillée et explication de l'IA en streaming. */
@Component({
  selector: 'app-result-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, RouterLink, StreamingExplanationComponent],
  template: `
    @if (result.hasValue()) {
      @let summary = result.value().summary;
      @let level = levelOf(summary.grade20);
      <section class="card score">
        <div class="ring" [style.--percent]="summary.grade20 * 5" [style.--color]="'var(--' + level + ')'">
          <strong>{{ summary.grade20 }}</strong><small>/20</small>
        </div>
        <div class="stack">
          <h1>{{ summary.quizTitle }}</h1>
          <p class="muted">{{ summary.score }} bonne(s) réponse(s) sur {{ summary.total }} · {{ levels[level] }}</p>
          <a mat-stroked-button routerLink="/student/quizzes"><mat-icon>arrow_back</mat-icon> Retour aux quiz</a>
        </div>
      </section>

      <h2 class="section-title">Correction</h2>
      @for (q of result.value().questions; track q.questionId; let i = $index) {
        <section class="card question">
          <div class="row">
            <span class="chip" [class.ok]="q.correct" [class.bad]="!q.correct">
              <mat-icon>{{ q.correct ? 'check' : 'close' }}</mat-icon>{{ q.correct ? 'Juste' : 'Faux' }}
            </span>
            <span class="muted small">Question {{ i + 1 }}</span>
          </div>
          <h3>{{ q.statement }}</h3>
          <ul>
            @for (c of q.choices; track c.id) {
              <li [class.right]="q.correctChoiceIds.includes(c.id)" [class.wrong]="q.chosenChoiceIds.includes(c.id) && !q.correctChoiceIds.includes(c.id)">
                {{ c.text }}
                <span class="tags">
                  @if (q.chosenChoiceIds.includes(c.id)) { <span class="chip" [class.ok]="q.correctChoiceIds.includes(c.id)" [class.bad]="!q.correctChoiceIds.includes(c.id)">votre réponse</span> }
                  @if (q.correctChoiceIds.includes(c.id)) { <span class="chip ok">bonne réponse</span> }
                </span>
              </li>
            }
          </ul>
          @if (!q.chosenChoiceIds.length) { <p class="muted small">Vous n'avez pas répondu à cette question.</p> }
          @if (q.explanation) { <p class="explanation"><mat-icon>lightbulb</mat-icon>{{ q.explanation }}</p> }
          @if (!q.correct) { <app-streaming-explanation [question]="q.statement" [context]="contextFor(q)" /> }
        </section>
      }
    } @else if (result.error(); as error) {
      <div class="empty"><mat-icon>error</mat-icon><p>{{ message(error) }}</p></div>
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
  styles: `
    .score { display: flex; align-items: center; gap: 28px; flex-wrap: wrap; padding: 28px; }
    .score h1 { font: var(--mat-sys-headline-small); font-weight: 700; }
    .score a { align-self: flex-start; }
    /* Anneau de progression : un dégradé conique rempli à hauteur de la note. */
    .ring { position: relative; display: grid; place-content: center; grid-auto-flow: column; align-items: baseline;
            width: 128px; height: 128px; border-radius: 50%; color: var(--color);
            background: conic-gradient(var(--color) calc(var(--percent) * 1%), var(--mat-sys-surface-container-high) 0); }
    .ring::before { content: ''; position: absolute; inset: 12px; border-radius: 50%; background: var(--mat-sys-surface-container-lowest); }
    .ring strong, .ring small { position: relative; }
    .ring strong { font-size: 38px; font-weight: 800; }
    .question { margin-bottom: 16px; display: flex; flex-direction: column; gap: 12px; }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; }
    ul { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 6px; }
    li { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 14px; border-radius: 12px;
         background: var(--mat-sys-surface-container); }
    li.right { background: var(--ok-bg); font-weight: 600; }
    li.wrong { background: var(--bad-bg); }
    .tags { display: flex; gap: 6px; }
    .explanation { display: flex; gap: 10px; padding: 12px 14px; border-radius: 12px; background: var(--warn-bg); }
    .explanation mat-icon { color: var(--warn); flex: none; }
  `,
})
export class ResultPage {
  readonly id = input.required<string>();

  protected readonly result = inject(Api).myResult(this.id);
  protected readonly levels = LEVELS;
  protected readonly message = errorMessage;

  protected levelOf(grade: number): keyof typeof LEVELS {
    return grade >= 14 ? 'ok' : grade >= 10 ? 'warn' : 'bad';
  }

  /** Contexte donné à l'IA : la réponse de l'étudiant, la bonne réponse et l'explication validée par l'enseignant. */
  protected contextFor(q: CorrectedQuestion): string {
    const texts = (ids: number[]) => q.choices.filter((c) => ids.includes(c.id)).map((c) => c.text).join(' ; ') || 'aucune réponse';
    return `Réponse de l'étudiant : ${texts(q.chosenChoiceIds)}. Bonne(s) réponse(s) : ${texts(q.correctChoiceIds)}. `
      + `Explication de l'enseignant : ${q.explanation || 'aucune'}. `
      + `Explique pourquoi la bonne réponse est correcte et pourquoi celle de l'étudiant ne l'est pas.`;
  }
}
