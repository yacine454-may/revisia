import { Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { DIFFICULTY_LABELS, Difficulty } from '../../core/models';

/**
 * [FRONTEND - composant web n°1] Carte d'un quiz. Composant Angular ET Web Component standard
 * <revisia-quiz-card> grâce à Angular Elements (voir main.ts) : c'est sous cette forme que le catalogue l'utilise.
 * Entrées simples (texte, nombre, booléen) => propriétés DOM ; sortie "action" => événement DOM.
 */
// [EXPLICATION] COMPOSANT réutilisable : la CARTE d'un quiz (image, difficulté, titre, nombre de questions,
// bouton).
// Utilisée dans le catalogue étudiant sous forme de balise <revisia-quiz-card> (voir main.ts). Pour changer
// ce qu'il y a DANS chaque carte, c'est ici.
@Component({
  selector: 'app-quiz-card',
  imports: [MatButtonModule, MatIconModule],
  template: `
    <article class="card lift">
      <!-- [EXPLICATION] Haut de la carte : image du cours, pastille de difficulté et pastille « Terminé » si le quiz est déjà passé. -->
      <div class="cover" [style.background-image]="coverUrl() ? 'url(' + coverUrl() + ')' : null">
        @if (!coverUrl()) { <mat-icon>quiz</mat-icon> }
        <span class="chip" [class]="'chip ' + difficulty()">{{ labels[difficulty()] }}</span>
        @if (done()) { <span class="chip ok done"><mat-icon>check</mat-icon> Terminé</span> }
      </div>
      <div class="body">
        @if (subtitle()) { <p class="subtitle">{{ subtitle() }}</p> }
        <h3>{{ quizTitle() }}</h3>
        <p class="muted small">{{ questionCount() }} questions</p>
      </div>
      <!-- [EXPLICATION] Le bouton change : « Voir mon résultat » si le quiz est déjà passé, sinon « Commencer ». -->
      @if (done()) {
        <button mat-stroked-button (click)="action.emit(quizId())"><mat-icon>visibility</mat-icon> Voir mon résultat</button>
      } @else {
        <button mat-flat-button (click)="action.emit(quizId())"><mat-icon>play_arrow</mat-icon> Commencer</button>
      }
    </article>
  `,
  styles: `
    :host { display: block; }
    .card { height: 100%; display: flex; flex-direction: column; padding: 0; overflow: hidden; }
    .cover { position: relative; height: 140px; display: grid; place-items: center; background: var(--gradient) center / cover no-repeat; }
    .cover > mat-icon { font-size: 52px; width: 52px; height: 52px; color: rgb(255 255 255 / 85%); }
    .cover .chip { position: absolute; top: 12px; left: 12px; background: var(--mat-sys-surface-container-lowest); }
    .cover .done { left: auto; right: 12px; background: var(--ok-bg); }
    .EASY { color: var(--ok); } .MEDIUM { color: var(--warn); } .HARD { color: var(--bad); }
    .body { flex: 1; padding: 16px 18px 12px; }
    .subtitle { font: var(--mat-sys-label-small); text-transform: uppercase; letter-spacing: 0.06em; color: var(--mat-sys-primary); margin-bottom: 4px; }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; margin-bottom: 6px; }
    button { margin: 0 18px 18px; }
  `,
})
// [EXPLICATION] Les ENTRÉES de la carte (input) : la page qui l'utilise les remplit avec [quizTitle]="...",
// etc.
// La SORTIE action (output) prévient la page quand on clique sur le bouton.
export class QuizCardComponent {
  protected readonly labels = DIFFICULTY_LABELS;

  readonly quizId = input(0);
  readonly quizTitle = input('');
  readonly subtitle = input('');
  readonly difficulty = input<Difficulty>('MEDIUM');
  readonly questionCount = input(0);
  readonly coverUrl = input('');
  /** Quiz déjà passé : le bouton devient « Voir mon résultat ». */
  readonly done = input(false);

  readonly action = output<number>();
}
