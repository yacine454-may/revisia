import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, linkedSignal, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatSelectModule } from '@angular/material/select';
import { MatSliderModule } from '@angular/material/slider';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { Api, errorMessage } from '../../core/api';
import { Difficulty, DIFFICULTY_LABELS, QuizSummary } from '../../core/models';
import { TeacherNotifications } from '../../core/notifications';
import { StatusBadgeComponent } from '../../shared/components/status-badge.component';

/**
 * [FRONTEND - page enseignant] Lancer une génération (réponse immédiate 202, l'IA travaille en arrière-plan)
 * et suivre ses quiz : la liste se met à jour toute seule grâce aux notifications SSE.
 */
// [EXPLICATION] PAGE /teacher/quizzes : « Mes quiz » de l'enseignant. Il choisit un cours, une difficulté et
// un nombre de questions, puis l'IA génère un brouillon. La liste montre l'état de chaque quiz.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-quizzes-page',
  imports: [MatFormFieldModule, MatSelectModule, MatSliderModule, MatButtonModule, MatIconModule, MatTooltipModule,
    RouterLink, DatePipe, StatusBadgeComponent],
  template: `
    <header class="page-header">
      <div><h1>Mes quiz</h1><p>L'IA propose, vous décidez : aucun quiz n'est visible des étudiants avant votre publication.</p></div>
    </header>

    <!-- [EXPLICATION] Bloc « Générer un quiz avec l'IA » : cours, difficulté, nombre de questions (curseur de 5 à 20) et bouton Générer. -->
    <section class="card generate">
      <h2><span class="icon"><mat-icon>auto_awesome</mat-icon></span> Générer un quiz avec l'IA</h2>
      <div class="row">
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="course">
          <mat-label>Cours</mat-label>
          <mat-select [(value)]="selectedCourse">
            @for (c of courseList(); track c.id) { <mat-option [value]="c.id">{{ c.title }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Difficulté</mat-label>
          <mat-select [(value)]="difficulty">
            @for (d of difficulties; track d) { <mat-option [value]="d">{{ labels[d] }}</mat-option> }
          </mat-select>
        </mat-form-field>
        <div class="count">
          <span class="small muted">{{ questionCount() }} questions</span>
          <mat-slider min="5" max="20" step="1" discrete>
            <input matSliderThumb [(value)]="questionCount" aria-label="Nombre de questions" />
          </mat-slider>
        </div>
        <button mat-flat-button (click)="generate()" [disabled]="!selectedCourse() || sending()"><mat-icon>bolt</mat-icon> Générer</button>
      </div>
    </section>

    <!-- [EXPLICATION] La liste des quiz de l'enseignant, avec leur état : génération en cours, brouillon, publié ou échec. -->
    <div class="stack">
      @for (q of list(); track q.id) {
        <article class="card quiz">
          <div class="info">
            <h3>{{ q.title }}</h3>
            <p class="muted small">
              {{ courseTitle(q.courseId) }} · {{ labels[q.difficulty] }} ·
              {{ q.status === 'GENERATING' ? q.requestedCount + ' questions demandées' : q.questionCount + ' questions' }} ·
              {{ q.createdAt | date: 'dd/MM HH:mm' }}
            </p>
            @if (q.failureReason) { <p class="error-text small">{{ q.failureReason }}</p> }
          </div>
          <app-status-badge [status]="q.status" />
          <div class="row">
            <!-- [EXPLICATION] Les boutons dépendent de l'état : Relire (brouillon), Voir et Statistiques (publié), Relancer (échec). -->
            @switch (q.status) {
              @case ('DRAFT') { <a mat-flat-button [routerLink]="[q.id, 'review']"><mat-icon>rate_review</mat-icon> Relire</a> }
              @case ('PUBLISHED') {
                <a mat-stroked-button [routerLink]="[q.id, 'review']">Voir</a>
                <a mat-stroked-button routerLink="/teacher/dashboard" [queryParams]="{ quizId: q.id }"><mat-icon>insights</mat-icon> Résultats</a>
              }
              @case ('FAILED') { <button mat-stroked-button (click)="retry(q)"><mat-icon>refresh</mat-icon> Relancer</button> }
            }
            @if (q.status === 'DRAFT' || q.status === 'FAILED') {
              <button mat-icon-button (click)="remove(q)" matTooltip="Supprimer" aria-label="Supprimer"><mat-icon>delete</mat-icon></button>
            }
          </div>
        </article>
      } @empty {
        <div class="empty"><mat-icon>quiz</mat-icon><p>Aucun quiz pour l'instant : générez-en un à partir d'un cours.</p></div>
      }
    </div>
  `,
  styles: `
    .generate { margin-bottom: 28px; display: flex; flex-direction: column; gap: 18px;
                background: linear-gradient(135deg, var(--mat-sys-primary-container), var(--mat-sys-surface-container-lowest) 70%); }
    h2 { display: flex; align-items: center; gap: 12px; font: var(--mat-sys-title-large); font-weight: 600; }
    .icon { display: grid; place-items: center; width: 40px; height: 40px; border-radius: 12px; background: var(--gradient); color: #fff; }
    .course { flex: 1; min-width: 240px; }
    .count { display: flex; flex-direction: column; width: 220px; }
    .count mat-slider { width: 100%; margin: 0; }
    .quiz { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; padding: 16px 20px; }
    .info { flex: 1; min-width: 240px; display: flex; flex-direction: column; gap: 4px; }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; }
  `,
})
// [EXPLICATION] LOGIQUE de la page.
export class QuizzesPage {
  /** ?courseId=... quand on arrive depuis « Mes cours ». */
  readonly courseId = input<string>();

  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);

  private readonly quizzes = this.api.myQuizzes();
  private readonly courses = this.api.myCourses();
  protected readonly list = computed(() => (this.quizzes.hasValue() ? this.quizzes.value() : []));
  protected readonly courseList = computed(() => (this.courses.hasValue() ? this.courses.value() : []));

  protected readonly labels = DIFFICULTY_LABELS;
  protected readonly difficulties: Difficulty[] = ['EASY', 'MEDIUM', 'HARD'];
  /** Cours de l'URL, sinon le premier ; reste modifiable par la liste déroulante. */
  // [EXPLICATION] Le cours choisi : celui de l'adresse (?courseId=) s'il y en a un, sinon le premier de la
  // liste.
  protected readonly selectedCourse = linkedSignal(() => Number(this.courseId()) || this.courseList()[0]?.id || null);
  protected readonly difficulty = signal<Difficulty>('MEDIUM');
  protected readonly questionCount = signal(10);
  protected readonly sending = signal(false);

  // [EXPLICATION] Quand une notification SSE arrive (« Brouillon prêt »), la ligne du quiz est mise à jour
  // sans recharger la page.
  constructor() {
    // Notification SSE reçue => on remplace la ligne du quiz concerné, sans recharger la page.
    const notifications = inject(TeacherNotifications);
    effect(() => {
      const updated = notifications.lastUpdate();
      if (updated) untracked(() => this.replace(updated));
    });
  }

  protected courseTitle(id: number): string {
    return this.courseList().find((c) => c.id === id)?.title ?? '';
  }

  // [EXPLICATION] Bouton Générer : POST /api/quizzes. Le backend répond tout de suite (202) et l'IA travaille
  // en arrière-plan.
  protected generate(): void {
    this.sending.set(true);
    this.api.generateQuiz(this.selectedCourse()!, this.questionCount(), this.difficulty()).subscribe({
      next: (quiz) => {
        this.quizzes.update((list) => [quiz, ...(list ?? [])]);
        this.snackBar.open("C'est parti : l'IA prépare le brouillon, vous serez prévenu.", 'OK', { duration: 5000 });
        this.sending.set(false);
      },
      error: (e) => {
        this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 });
        this.sending.set(false);
      },
    });
  }

  // [EXPLICATION] Bouton Relancer : refait la génération d'un quiz en échec.
  protected retry(quiz: QuizSummary): void {
    this.api.retryQuiz(quiz.id).subscribe({
      next: (updated) => this.replace(updated),
      error: (e) => this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }),
    });
  }

  protected remove(quiz: QuizSummary): void {
    if (!confirm(`Supprimer « ${quiz.title} » ?`)) return;
    this.api.deleteQuiz(quiz.id).subscribe({
      next: () => this.quizzes.update((list) => list?.filter((q) => q.id !== quiz.id) ?? []),
      error: (e) => this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }),
    });
  }

  private replace(updated: QuizSummary): void {
    this.quizzes.update((list) => list?.map((q) => (q.id === updated.id ? updated : q)) ?? []);
  }
}
