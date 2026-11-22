import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { AttemptApi } from '../../core/api';
import { AttemptSummary } from '../../core/models';

/** [FRONTEND - page étudiant] Historique de mes tentatives et moyenne générale. */
@Component({
  selector: 'app-my-results-page',
  imports: [MatTableModule, MatButtonModule, MatIconModule, MatProgressBarModule, RouterLink, DatePipe, DecimalPipe],
  template: `
    <div class="page-header">
      <div>
        <h1>Mes résultats</h1>
        @if (attempts().length) { <p>Moyenne générale : <strong>{{ average() | number: '1.1-1' }}/20</strong> sur {{ attempts().length }} quiz</p> }
      </div>
    </div>
    @if (loading()) { <mat-progress-bar mode="indeterminate" /> }
    @if (attempts().length) {
      <table mat-table [dataSource]="attempts()" class="full-width">
        <ng-container matColumnDef="quiz">
          <th mat-header-cell *matHeaderCellDef>Quiz</th>
          <td mat-cell *matCellDef="let a">{{ a.quizTitle }}</td>
        </ng-container>
        <ng-container matColumnDef="date">
          <th mat-header-cell *matHeaderCellDef>Date</th>
          <td mat-cell *matCellDef="let a">{{ a.submittedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
        </ng-container>
        <ng-container matColumnDef="score">
          <th mat-header-cell *matHeaderCellDef>Note</th>
          <td mat-cell *matCellDef="let a"><strong>{{ a.grade20 }}/20</strong> <span class="muted">({{ a.score }}/{{ a.total }})</span></td>
        </ng-container>
        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef></th>
          <td mat-cell *matCellDef="let a">
            <a mat-button [routerLink]="['/student/quizzes', a.quizId, 'result']"><mat-icon>visibility</mat-icon> Détail</a>
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columns"></tr>
        <tr mat-row *matRowDef="let row; columns: columns"></tr>
      </table>
    } @else if (!loading()) {
      <div class="empty"><mat-icon>grading</mat-icon><p>Vous n'avez encore passé aucun quiz.</p>
        <a mat-flat-button routerLink="/student/quizzes">Voir les quiz</a></div>
    }
  `,
})
export class MyResultsPage {
  protected readonly attempts = signal<AttemptSummary[]>([]);
  protected readonly loading = signal(true);
  protected readonly columns = ['quiz', 'date', 'score', 'actions'];
  protected readonly average = computed(() =>
    this.attempts().reduce((sum, a) => sum + a.grade20, 0) / (this.attempts().length || 1));

  constructor() {
    inject(AttemptApi).mine().subscribe({
      next: (list) => { this.attempts.set(list); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }
}
