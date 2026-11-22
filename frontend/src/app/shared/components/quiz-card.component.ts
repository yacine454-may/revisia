import { Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';

/**
 * [FRONTEND - composant web n°1] Carte d'un quiz (image de couverture, titre, difficulté, nombre de questions).
 * Composant Angular réutilisable ET exporté en Web Component standard <revisia-quiz-card>
 * grâce à Angular Elements (voir main.ts). Il est utilisé sous cette forme dans le catalogue étudiant.
 * Entrées simples (texte, nombre) pour pouvoir être passées en attributs HTML ;
 * sortie "action" émise comme événement DOM standard (CustomEvent).
 */
@Component({
  selector: 'app-quiz-card',
  imports: [MatCardModule, MatButtonModule, MatIconModule],
  template: `
    <mat-card class="card" appearance="outlined">
      <div class="cover" [style.background-image]="coverUrl() ? 'url(' + coverUrl() + ')' : null">
        @if (!coverUrl()) { <mat-icon>quiz</mat-icon> }
        <span class="difficulty" [class]="'difficulty ' + difficulty()">{{ difficultyLabel() }}</span>
      </div>
      <mat-card-content>
        @if (subtitle()) { <p class="subtitle">{{ subtitle() }}</p> }
        <h3>{{ quizTitle() }}</h3>
        <p class="meta"><mat-icon inline>help_outline</mat-icon> {{ questionCount() }} questions</p>
      </mat-card-content>
      <mat-card-actions align="end">
        <button mat-flat-button [disabled]="disabled()" (click)="action.emit(quizId())">
          <mat-icon>{{ actionIcon() }}</mat-icon> {{ actionLabel() }}
        </button>
      </mat-card-actions>
    </mat-card>
  `,
  styles: `
    :host { display: block; }
    .card { height: 100%; display: flex; flex-direction: column; overflow: hidden; }
    .cover { height: 130px; background: var(--mat-sys-primary-container) center/cover no-repeat;
             display: flex; align-items: center; justify-content: center; position: relative; }
    .cover mat-icon { font-size: 48px; width: 48px; height: 48px; color: var(--mat-sys-on-primary-container); }
    .difficulty { position: absolute; top: 8px; right: 8px; padding: 2px 10px; border-radius: 12px;
                  font-size: 12px; font-weight: 500; background: #fff; }
    .EASY { color: #1b5e20; } .MEDIUM { color: #e65100; } .HARD { color: #b71c1c; }
    mat-card-content { flex: 1; padding-top: 12px; }
    h3 { margin: 0 0 6px; font-size: 16px; line-height: 1.3; }
    .subtitle { margin: 0 0 4px; font-size: 12px; color: var(--mat-sys-on-surface-variant); text-transform: uppercase; }
    .meta { margin: 0; color: var(--mat-sys-on-surface-variant); font-size: 13px; }
  `,
})
export class QuizCardComponent {
  readonly quizId = input<number>(0);
  readonly quizTitle = input<string>('');
  readonly subtitle = input<string>('');
  readonly difficulty = input<string>('MEDIUM');
  readonly questionCount = input<number>(0);
  readonly coverUrl = input<string>('');
  readonly actionLabel = input<string>('Commencer');
  readonly actionIcon = input<string>('play_arrow');
  readonly disabled = input<boolean>(false);

  readonly action = output<number>();

  protected readonly difficultyLabel = computed(
    () => ({ EASY: 'Facile', MEDIUM: 'Moyen', HARD: 'Difficile' })[this.difficulty()] ?? this.difficulty(),
  );
}
