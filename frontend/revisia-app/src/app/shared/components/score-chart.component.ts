import { Component, computed, input } from '@angular/core';

/** Du rouge (notes basses) au vert (notes hautes). */
const COLORS = ['#ef4444', '#f97316', '#eab308', '#84cc16', '#22c55e'];

/** [FRONTEND - composant web n°4] Histogramme de la répartition des notes, en simple HTML/CSS. */
// [EXPLICATION] COMPOSANT réutilisable : l'histogramme de la répartition des notes du tableau de bord, en
// simple HTML/CSS. Chaque barre a une hauteur proportionnelle au nombre d'étudiants.
@Component({
  selector: 'app-score-chart',
  template: `
    <div class="chart" role="img" aria-label="Répartition des notes">
      @for (bucket of buckets(); track bucket.label; let i = $index) {
        <div class="column">
          <span class="count">{{ bucket.count }}</span>
          <div class="bar" [style.height.%]="(100 * bucket.count) / max()" [style.background]="colors[i]"></div>
          <span class="label">{{ bucket.label }}</span>
        </div>
      }
    </div>
  `,
  styles: `
    .chart { display: flex; align-items: stretch; gap: 14px; height: 240px; padding-top: 8px; }
    .column { flex: 1; display: flex; flex-direction: column; justify-content: flex-end; align-items: center; gap: 6px; }
    .bar { width: 100%; min-height: 4px; border-radius: 10px 10px 4px 4px; transition: height 0.4s; }
    .count { font-weight: 700; }
    .label { font: var(--mat-sys-label-medium); color: var(--mat-sys-on-surface-variant); }
  `,
})
export class ScoreChartComponent {
  readonly buckets = input.required<{ label: string; count: number }[]>();
  protected readonly colors = COLORS;
  protected readonly max = computed(() => Math.max(1, ...this.buckets().map((b) => b.count)));
}
