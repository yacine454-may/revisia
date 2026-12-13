import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { QuizStatus, STATUS_LABELS } from '../../core/models';

// [EXPLICATION] Couleur et icône de la pastille pour chaque état du quiz.
const STYLE: Record<QuizStatus, { color: string; icon: string }> = {
  GENERATING: { color: 'info', icon: '' },
  DRAFT: { color: 'warn', icon: 'edit_note' },
  PUBLISHED: { color: 'ok', icon: 'public' },
  FAILED: { color: 'bad', icon: 'error' },
};

/** [FRONTEND - composant web n°5] Pastille de statut d'un quiz (animée pendant la génération IA). */
// [EXPLICATION] COMPOSANT réutilisable : la pastille d'état d'un quiz (Génération en cours, Brouillon,
// Publié, Échec).
@Component({
  selector: 'app-status-badge',
  imports: [MatIconModule, MatProgressSpinnerModule],
  template: `
    <span class="chip" [class]="'chip ' + style[status()].color">
      @if (status() === 'GENERATING') { <mat-spinner diameter="14" strokeWidth="2" /> }
      @else { <mat-icon>{{ style[status()].icon }}</mat-icon> }
      {{ labels[status()] }}
    </span>
  `,
})
export class StatusBadgeComponent {
  readonly status = input.required<QuizStatus>();
  protected readonly style = STYLE;
  protected readonly labels = STATUS_LABELS;
}
