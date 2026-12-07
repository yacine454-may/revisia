import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api';

/** [FRONTEND - page étudiant] Historique de mes tentatives et moyenne générale. */
@Component({
  selector: 'app-my-results-page',
  imports: [MatButtonModule, MatIconModule, MatProgressBarModule, RouterLink, DatePipe, DecimalPipe],
  template: `
    <header class="page-header"><div><h1>Mes résultats</h1><p>Toutes vos tentatives et votre progression.</p></div></header>
    @if (attempts.isLoading()) { <mat-progress-bar mode="indeterminate" /> }

    @if (list().length) {
      <div class="kpis">
        <div class="card kpi"><mat-icon>task_alt</mat-icon><strong>{{ list().length }}</strong><span>quiz passés</span></div>
        <div class="card kpi"><mat-icon>functions</mat-icon><strong>{{ average() | number: '1.1-1' }}</strong><span>moyenne /20</span></div>
        <div class="card kpi"><mat-icon>emoji_events</mat-icon><strong>{{ best() }}</strong><span>meilleure note</span></div>
      </div>
      <div class="card" style="padding: 8px">
        <table class="table">
          <tr><th>Quiz</th><th>Date</th><th>Note</th><th></th></tr>
          @for (a of list(); track a.id) {
            <tr>
              <td><strong>{{ a.quizTitle }}</strong></td>
              <td class="muted">{{ a.submittedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
              <td><span class="chip" [class.ok]="a.grade20 >= 14" [class.warn]="a.grade20 >= 10 && a.grade20 < 14"
                        [class.bad]="a.grade20 < 10">{{ a.grade20 }}/20</span> <span class="muted small">{{ a.score }}/{{ a.total }}</span></td>
              <td><a mat-button [routerLink]="['/student/quizzes', a.quizId, 'result']">Détail</a></td>
            </tr>
          }
        </table>
      </div>
    } @else if (!attempts.isLoading()) {
      <div class="empty">
        <mat-icon>emoji_events</mat-icon><p>Vous n'avez encore passé aucun quiz.</p>
        <a mat-flat-button routerLink="/student/quizzes">Voir les quiz</a>
      </div>
    }
  `,
})
export class MyResultsPage {
  protected readonly attempts = inject(Api).myAttempts();
  protected readonly list = computed(() => (this.attempts.hasValue() ? this.attempts.value() : []));
  protected readonly average = computed(() => this.list().reduce((sum, a) => sum + a.grade20, 0) / (this.list().length || 1));
  protected readonly best = computed(() => Math.max(0, ...this.list().map((a) => a.grade20)));
}
