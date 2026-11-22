import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatSelectModule } from '@angular/material/select';
import { MatSliderModule } from '@angular/material/slider';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { CourseApi, QuizApi } from '../../core/api';
import { errorMessage } from '../../core/auth.interceptor';
import { Course, Difficulty, DIFFICULTY_LABELS, QuizSummary } from '../../core/models';
import { TeacherNotificationsService } from '../../core/teacher-notifications.service';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

/**
 * [FRONTEND - page enseignant] Lancer une génération (réponse immédiate 202, l'IA travaille en arrière-plan)
 * et suivre ses quiz : la liste se met à jour toute seule grâce aux notifications SSE.
 */
@Component({
  selector: 'app-quizzes-page',
  imports: [MatCardModule, MatFormFieldModule, MatSelectModule, MatSliderModule, MatButtonModule, MatIconModule,
    MatTooltipModule, RouterLink, DatePipe, StatusBadgeComponent],
  template: `
    <div class="page-header">
      <div><h1>Mes quiz</h1><p>L'IA propose, vous décidez : aucun quiz n'est visible des étudiants avant votre publication.</p></div>
    </div>

    <mat-card appearance="outlined" class="generate">
      <mat-card-header><mat-card-title><mat-icon inline>auto_awesome</mat-icon> Générer un quiz avec l'IA</mat-card-title></mat-card-header>
      <mat-card-content class="row">
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="course">
          <mat-label>Cours</mat-label>
          <mat-select [value]="selectedCourse()" (selectionChange)="selectedCourse.set($event.value)">
            @for (c of courses(); track c.id) { <mat-option [value]="c.id">{{ c.title }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Difficulté</mat-label>
          <mat-select [value]="difficulty()" (selectionChange)="difficulty.set($event.value)">
            @for (d of difficulties; track d) { <mat-option [value]="d">{{ labels[d] }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <div class="slider">
          <span>{{ questionCount() }} questions</span>
          <mat-slider min="5" max="20" step="1" discrete>
            <input matSliderThumb [value]="questionCount()" (valueChange)="questionCount.set($event)" aria-label="Nombre de questions" />
          </mat-slider>
        </div>
        <button mat-flat-button (click)="generate()" [disabled]="!selectedCourse() || sending()">
          <mat-icon>bolt</mat-icon> Générer
        </button>
      </mat-card-content>
    </mat-card>

    @for (q of quizzes(); track q.id) {
      <mat-card appearance="outlined" class="quiz">
        <mat-card-content class="line">
          <div class="info">
            <h3>{{ q.title }}</h3>
            <p class="muted">
              {{ courseTitle(q.courseId) }} · {{ labels[q.difficulty] }} ·
              {{ q.status === 'GENERATING' ? q.requestedCount + ' questions demandées' : q.questionCount + ' questions' }} ·
              {{ q.createdAt | date: 'dd/MM HH:mm' }}
            </p>
            @if (q.failureReason) { <p class="error"><mat-icon inline>error</mat-icon> {{ q.failureReason }}</p> }
          </div>
          <app-status-badge [status]="q.status" />
          <div class="actions">
            @switch (q.status) {
              @case ('DRAFT') { <a mat-flat-button [routerLink]="[q.id, 'review']"><mat-icon>rate_review</mat-icon> Relire</a> }
              @case ('PUBLISHED') { <a mat-stroked-button routerLink="/teacher/dashboard" [queryParams]="{ quizId: q.id }"><mat-icon>insights</mat-icon> Résultats</a> }
              @case ('FAILED') { <button mat-stroked-button (click)="retry(q)"><mat-icon>refresh</mat-icon> Relancer</button> }
            }
            @if (q.status !== 'PUBLISHED' && q.status !== 'GENERATING') {
              <button mat-icon-button (click)="remove(q)" matTooltip="Supprimer" aria-label="Supprimer"><mat-icon>delete</mat-icon></button>
            }
          </div>
        </mat-card-content>
      </mat-card>
    } @empty {
      <div class="empty"><mat-icon>quiz</mat-icon><p>Aucun quiz pour l'instant : générez-en un à partir d'un cours.</p></div>
    }
  `,
  styles: `
    .generate { margin-bottom: 24px; }
    .generate .row { padding-top: 12px; }
    .course { min-width: 260px; flex: 1; }
    .slider { display: flex; flex-direction: column; width: 220px; font-size: 13px; }
    .slider mat-slider { width: 100%; margin: 0; }
    .quiz { margin-bottom: 10px; }
    .line { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; }
    .info { flex: 1; min-width: 240px; }
    h3 { margin: 0 0 4px; font-weight: 500; }
    p { margin: 0; }
    .error { color: #b71c1c; margin-top: 4px; }
    .actions { display: flex; gap: 6px; align-items: center; }
  `,
})
export class QuizzesPage {
  /** ?courseId=... quand on arrive depuis "Mes cours". */
  readonly courseId = input<string>();

  private readonly quizApi = inject(QuizApi);
  private readonly courseApi = inject(CourseApi);
  private readonly notifications = inject(TeacherNotificationsService);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly labels = DIFFICULTY_LABELS;
  protected readonly difficulties: Difficulty[] = ['EASY', 'MEDIUM', 'HARD'];
  protected readonly quizzes = signal<QuizSummary[]>([]);
  protected readonly courses = signal<Course[]>([]);
  protected readonly selectedCourse = signal<number | null>(null);
  protected readonly difficulty = signal<Difficulty>('MEDIUM');
  protected readonly questionCount = signal(10);
  protected readonly sending = signal(false);
  private readonly courseTitles = computed(() => new Map(this.courses().map((c) => [c.id, c.title])));

  constructor() {
    this.load();
    this.courseApi.mine().subscribe((list) => {
      this.courses.set(list);
      this.selectedCourse.set(this.courseId() ? +this.courseId()! : list[0]?.id ?? null);
    });
    // Notification SSE reçue => on remplace la ligne du quiz concerné (sans recharger la page).
    effect(() => {
      const update = this.notifications.lastUpdate();
      if (update) untracked(() => this.quizzes.update((list) => list.map((q) => (q.id === update.id ? update : q))));
    });
  }

  protected courseTitle(id: number): string {
    return this.courseTitles().get(id) ?? '';
  }

  protected generate(): void {
    this.sending.set(true);
    this.quizApi.generate(this.selectedCourse()!, this.questionCount(), this.difficulty()).subscribe({
      next: (quiz) => {
        this.quizzes.update((list) => [quiz, ...list]);
        this.snackBar.open("Demande prise en compte : l'IA prépare le brouillon, vous serez prévenu.", 'OK', { duration: 5000 });
        this.sending.set(false);
      },
      error: (e) => {
        this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 });
        this.sending.set(false);
      },
    });
  }

  protected retry(quiz: QuizSummary): void {
    this.quizApi.retry(quiz.id).subscribe({
      next: (updated) => this.quizzes.update((list) => list.map((q) => (q.id === updated.id ? updated : q))),
      error: (e) => this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }),
    });
  }

  protected remove(quiz: QuizSummary): void {
    if (!confirm(`Supprimer « ${quiz.title} » ?`)) return;
    this.quizApi.delete(quiz.id).subscribe({
      next: () => this.quizzes.update((list) => list.filter((q) => q.id !== quiz.id)),
      error: (e) => this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }),
    });
  }

  private load(): void {
    this.quizApi.mine().subscribe((list) => this.quizzes.set(list));
  }
}
