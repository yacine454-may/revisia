import { inject, Injectable, signal } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { Subscription, timer } from 'rxjs';
import { Api } from './api';
import { QuizSummary } from './models';

/**
 * [FRONTEND] Écoute le flux SSE de quiz-service tant qu'un enseignant est connecté.
 * Quand un brouillon est prêt (ou en échec) : notification + signal `lastUpdate`
 * (la page « Mes quiz » le lit et se met à jour toute seule).
 */
@Injectable({ providedIn: 'root' })
// [EXPLICATION] Notifications de l'ENSEIGNANT : écoute le flux SSE /api/quizzes/events de quiz-service.
// Démarré par app.ts quand un enseignant est connecté.
export class TeacherNotifications {
  private readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);
  private readonly router = inject(Router);
  private subscription?: Subscription;

  readonly lastUpdate = signal<QuizSummary | null>(null);

  start(): void {
    if (this.subscription) return;
    this.subscription = this.api.quizEvents().subscribe({
      next: (e) => {
        if (e.event === 'quiz-status') this.notify(JSON.parse(e.data));
      },
      // Connexion coupée (redémarrage d'un service...) : on se reconnecte après 5 s.
      error: () => this.reconnect(),
      complete: () => this.reconnect(),
    });
  }

  stop(): void {
    this.subscription?.unsubscribe();
    this.subscription = undefined;
  }

  // [EXPLICATION] Affiche un message en bas de l'écran : « Brouillon prêt » (bouton Relire) ou « Échec de la
  // génération ».
  private notify(quiz: QuizSummary): void {
    this.lastUpdate.set(quiz);
    if (quiz.status === 'DRAFT') {
      this.snackBar.open(`Brouillon prêt : « ${quiz.title} » (${quiz.questionCount} questions)`, 'Relire', { duration: 10000 })
        .onAction().subscribe(() => this.router.navigate(['/teacher/quizzes', quiz.id, 'review']));
    } else if (quiz.status === 'FAILED') {
      this.snackBar.open(`Échec de la génération : ${quiz.failureReason ?? ''}`, 'OK', { duration: 10000 });
    }
  }

  // [EXPLICATION] Si la connexion est coupée (service redémarré...), on réessaie 5 secondes plus tard.
  private reconnect(): void {
    this.subscription = undefined;
    timer(5000).subscribe(() => this.start());
  }
}
