import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { Api, errorMessage } from '../../core/api';
import { Course } from '../../core/models';

/** [FRONTEND - page enseignant] Mes cours : dépôt d'un PDF (+ couverture), modification, suppression, génération d'un quiz. */
// [EXPLICATION] PAGE /teacher/courses : « Mes cours » de l'enseignant. Il dépose un cours en PDF (avec une
// image de couverture), le modifie, le supprime, et lance la génération d'un quiz.
// Le fichier a 3 parties : template (le HTML affiché), styles (le CSS de cette page) et la classe en bas
// (données et fonctions).
@Component({
  selector: 'app-courses-page',
  imports: [FormsModule, MatButtonModule, MatIconModule, MatFormFieldModule, MatInputModule, MatProgressBarModule, MatTooltipModule, RouterLink],
  template: `
    <header class="page-header">
      <div><h1>Mes cours</h1><p>Déposez un cours au format PDF, puis demandez à l'IA d'en tirer un quiz.</p></div>
      @if (!showForm()) { <button mat-flat-button (click)="formOpen.set(true)"><mat-icon>add</mat-icon> Nouveau cours</button> }
    </header>

    @if (showForm()) {
      <!-- [EXPLICATION] Formulaire de dépôt d'un cours : titre, description, fichier PDF et image. Le bouton envoie tout à course-service via upload(). -->
      <form class="card stack upload" (ngSubmit)="upload()">
        <h2>Déposer un nouveau cours</h2>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Titre du cours</mat-label>
          <input matInput name="title" [(ngModel)]="title" />
        </mat-form-field>
        <mat-form-field appearance="outline" subscriptSizing="dynamic">
          <mat-label>Description (facultatif)</mat-label>
          <textarea matInput rows="2" name="description" [(ngModel)]="description"></textarea>
        </mat-form-field>
        <div class="row">
          <label class="file-drop" [class.chosen]="pdf()">
            <mat-icon>picture_as_pdf</mat-icon>{{ pdf()?.name ?? 'Choisir le PDF du cours (10 Mo max)' }}
            <input type="file" accept="application/pdf" hidden (change)="pdf.set(fileOf($event))" />
          </label>
          <label class="file-drop" [class.chosen]="cover()">
            <mat-icon>image</mat-icon>{{ cover()?.name ?? 'Image de couverture (facultatif)' }}
            <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="cover.set(fileOf($event))" />
          </label>
        </div>
        @if (uploading()) { <mat-progress-bar mode="indeterminate" /> }
        <div class="row">
          <span class="spacer"></span>
          @if (list().length) { <button mat-button type="button" (click)="formOpen.set(false)">Annuler</button> }
          <button mat-flat-button type="submit" [disabled]="!title().trim() || !pdf() || uploading()">
            <mat-icon>cloud_upload</mat-icon> Déposer le cours
          </button>
        </div>
      </form>
    }

    <!-- [EXPLICATION] La grille des cours de l'enseignant : une carte par cours. -->
    <div class="grid">
      @for (c of list(); track c.id) {
        <article class="card lift course">
          <div class="cover" [style.background-image]="c.coverUrl ? 'url(' + c.coverUrl + ')' : null">
            <label class="cover-btn" matTooltip="Changer l'image de couverture">
              <mat-icon>photo_camera</mat-icon>
              <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="changeCover(c, $event)" />
            </label>
          </div>
          <!-- [EXPLICATION] Mode modification d'une carte (après un clic sur le crayon) : champs titre et description. -->
          @if (editing() === c.id) {
            <div class="body">
              <mat-form-field appearance="outline" subscriptSizing="dynamic" class="full-width">
                <mat-label>Titre</mat-label>
                <input matInput [(ngModel)]="editTitle" />
              </mat-form-field>
              <mat-form-field appearance="outline" subscriptSizing="dynamic" class="full-width">
                <mat-label>Description</mat-label>
                <textarea matInput rows="2" [(ngModel)]="editDescription"></textarea>
              </mat-form-field>
            </div>
            <div class="row actions">
              <span class="spacer"></span>
              <button mat-button (click)="editing.set(null)">Annuler</button>
              <button mat-flat-button (click)="saveEdit(c)" [disabled]="!editTitle().trim()"><mat-icon>save</mat-icon> Enregistrer</button>
            </div>
          } @else {
            <div class="body">
              <h3>{{ c.title }}</h3>
              <p class="muted small">{{ c.description }}</p>
              <span class="chip"><mat-icon>description</mat-icon>{{ c.pageCount }} page(s)</span>
            </div>
            <div class="row actions">
              <button mat-icon-button (click)="api.openPdf(c)" matTooltip="Voir le PDF" aria-label="Voir le PDF"><mat-icon>visibility</mat-icon></button>
              <button mat-icon-button (click)="startEdit(c)" matTooltip="Modifier" aria-label="Modifier"><mat-icon>edit</mat-icon></button>
              <button mat-icon-button class="danger" (click)="remove(c)" matTooltip="Supprimer" aria-label="Supprimer"><mat-icon>delete</mat-icon></button>
              <span class="spacer"></span>
              <!-- [EXPLICATION] Bouton « Générer un quiz » : ouvre la page Mes quiz avec ce cours déjà choisi (?courseId=...). -->
              <a mat-flat-button routerLink="/teacher/quizzes" [queryParams]="{ courseId: c.id }"><mat-icon>auto_awesome</mat-icon> Générer un quiz</a>
            </div>
          }
        </article>
      }
    </div>
  `,
  styles: `
    .upload { margin-bottom: 28px; }
    .upload h2 { font: var(--mat-sys-title-large); font-weight: 600; }
    .course { padding: 0; overflow: hidden; display: flex; flex-direction: column; }
    .cover { position: relative; height: 130px; background: var(--gradient) center / cover no-repeat; }
    .cover-btn { position: absolute; right: 10px; bottom: 10px; display: grid; place-items: center; width: 36px; height: 36px;
                 border-radius: 50%; cursor: pointer; background: rgb(0 0 0 / 45%); color: #fff; }
    .danger { color: var(--bad); }
    .body { flex: 1; padding: 16px 18px; display: flex; flex-direction: column; align-items: flex-start; gap: 8px; }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; }
    .actions { padding: 0 12px 14px; }
  `,
})
// [EXPLICATION] LOGIQUE de la page.
export class CoursesPage {
  protected readonly api = inject(Api);
  private readonly snackBar = inject(MatSnackBar);

  // [EXPLICATION] Les cours de l'enseignant connecté, lus dans course-service (GET /api/courses/mine).
  protected readonly courses = this.api.myCourses();
  protected readonly list = computed(() => (this.courses.hasValue() ? this.courses.value() : []));

  // Formulaire de dépôt (toujours ouvert tant qu'il n'y a aucun cours).
  protected readonly formOpen = signal(false);
  protected readonly showForm = computed(() => this.formOpen() || (!this.courses.isLoading() && !this.list().length));
  protected readonly title = signal('');
  protected readonly description = signal('');
  protected readonly pdf = signal<File | null>(null);
  protected readonly cover = signal<File | null>(null);
  protected readonly uploading = signal(false);

  // Modification d'un cours (une carte à la fois).
  protected readonly editing = signal<number | null>(null);
  protected readonly editTitle = signal('');
  protected readonly editDescription = signal('');

  protected startEdit(course: Course): void {
    this.editTitle.set(course.title);
    this.editDescription.set(course.description ?? '');
    this.editing.set(course.id);
  }

  protected saveEdit(course: Course): void {
    this.api.updateCourse(course.id, this.editTitle(), this.editDescription()).subscribe({
      next: (saved) => { this.replace(saved); this.editing.set(null); this.toast('Cours modifié.'); },
      error: (e) => this.toast(errorMessage(e)),
    });
  }

  protected changeCover(course: Course, event: Event): void {
    const file = this.fileOf(event);
    if (!file) return;
    this.api.updateCover(course.id, file).subscribe({
      next: (saved) => { this.replace(saved); this.toast('Image de couverture changée.'); },
      error: (e) => this.toast(errorMessage(e)),
    });
  }

  /** Refusé par le backend si des quiz ont été créés à partir de ce cours. */
  // [EXPLICATION] Suppression d'un cours : le backend refuse si des quiz ont été créés à partir de ce cours.
  protected remove(course: Course): void {
    if (!confirm(`Supprimer le cours « ${course.title} » et son PDF ?`)) return;
    this.api.deleteCourse(course.id).subscribe({
      next: () => { this.courses.update((list) => list?.filter((c) => c.id !== course.id) ?? []); this.toast('Cours supprimé.'); },
      error: (e) => this.toast(errorMessage(e)), // ex. « Ce cours a 2 quiz : supprimez d'abord les brouillons… »
    });
  }

  private replace(saved: Course): void {
    this.courses.update((list) => list?.map((c) => (c.id === saved.id ? saved : c)) ?? []);
  }

  private toast(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 6000 });
  }

  protected fileOf(event: Event): File | null {
    return (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  // [EXPLICATION] Envoie le nouveau cours à course-service (POST /api/courses). Le backend extrait le texte
  // du PDF pour l'IA.
  protected upload(): void {
    this.uploading.set(true);
    this.api.createCourse(this.title(), this.description(), this.pdf()!, this.cover()).subscribe({
      next: (course) => {
        this.snackBar.open(`Cours « ${course.title} » déposé (${course.pageCount} pages).`, 'OK', { duration: 4000 });
        this.title.set('');
        this.description.set('');
        this.pdf.set(null);
        this.cover.set(null);
        this.formOpen.set(false);
        this.uploading.set(false);
        this.courses.reload();
      },
      error: (e) => {
        this.snackBar.open(errorMessage(e), 'OK', { duration: 6000 }); // ex. « Aucun texte trouvé dans le PDF »
        this.uploading.set(false);
      },
    });
  }
}
