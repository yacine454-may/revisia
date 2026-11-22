import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { QuizStatus, STATUS_LABELS } from '../../core/models';

/** [FRONTEND - composant web n°5] Pastille de statut d'un quiz (avec animation pendant la génération IA). */
@Component({
  selector: 'app-status-badge',
  imports: [MatIconModule, MatProgressSpinnerModule],
  template: `
    <span class="badge" [class]="'badge ' + status()">
      @if (status() === 'GENERATING') {
        <mat-spinner diameter="14" strokeWidth="2" />
      } @else {
        <mat-icon inline>{{ icon() }}</mat-icon>
      }
      {{ label() }}
    </span>
  `,
  styles: `
    .badge { display: inline-flex; align-items: center; gap: 6px; padding: 3px 10px; border-radius: 14px;
             font-size: 12px; font-weight: 500; white-space: nowrap; }
    .GENERATING { background: #e3f2fd; color: #0d47a1; }
    .DRAFT { background: #fff3e0; color: #e65100; }
    .PUBLISHED { background: #e8f5e9; color: #1b5e20; }
    .FAILED { background: #ffebee; color: #b71c1c; }
  `,
})
export class StatusBadgeComponent {
  readonly status = input.required<QuizStatus>();
  protected readonly label = computed(() => STATUS_LABELS[this.status()]);
  protected readonly icon = computed(
    () => ({ GENERATING: '', DRAFT: 'edit_note', PUBLISHED: 'public', FAILED: 'error' })[this.status()],
  );
}
