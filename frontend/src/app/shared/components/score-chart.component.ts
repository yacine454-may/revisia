import { Component, computed, input } from '@angular/core';
import { ChartConfiguration } from 'chart.js';
import { BaseChartDirective } from 'ng2-charts';

/** [FRONTEND - composant web n°4] Histogramme de la répartition des notes (Chart.js via ng2-charts). */
@Component({
  selector: 'app-score-chart',
  imports: [BaseChartDirective],
  template: `
    <div class="wrap">
      <canvas baseChart type="bar" [data]="data()" [options]="options" aria-label="Répartition des notes"></canvas>
    </div>
  `,
  styles: `.wrap { position: relative; height: 260px; }`,
})
export class ScoreChartComponent {
  readonly buckets = input.required<{ label: string; count: number }[]>();

  protected readonly data = computed<ChartConfiguration<'bar'>['data']>(() => ({
    labels: this.buckets().map((b) => b.label + ' /20'),
    datasets: [{
      data: this.buckets().map((b) => b.count),
      label: 'Étudiants',
      backgroundColor: ['#ef5350', '#ffa726', '#ffee58', '#9ccc65', '#43a047'],
      borderRadius: 6,
    }],
  }));

  protected readonly options: ChartConfiguration<'bar'>['options'] = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: { legend: { display: false } },
    scales: { y: { beginAtZero: true, ticks: { precision: 0 }, title: { display: true, text: "Nombre d'étudiants" } } },
  };
}
