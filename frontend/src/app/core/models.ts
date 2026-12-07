// [FRONTEND] Types des données échangées avec le backend (miroir des DTO Java).

export type Role = 'TEACHER' | 'STUDENT';
export type QuizStatus = 'GENERATING' | 'DRAFT' | 'PUBLISHED' | 'FAILED';
export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD';

export interface User { id: number; email: string; name: string; role: Role; avatarUrl: string | null; }
export interface AuthResponse { token: string; expiresInSeconds: number; user: User; }

export interface Course {
  id: number;
  title: string;
  description: string | null;
  pageCount: number;
  coverUrl: string | null;
  pdfUrl: string;
}

export interface QuizSummary {
  id: number;
  courseId: number;
  title: string;
  difficulty: Difficulty;
  status: QuizStatus;
  questionCount: number;
  requestedCount: number;
  failureReason: string | null;
  createdAt: string;
}

// ----- Relecture (enseignant, GraphQL : les ID arrivent en texte) -----
export interface Choice { id: string; text: string; correct: boolean; }
export interface Question {
  id: string;
  statement: string;
  explanation: string | null;
  imageUrl: string | null;
  aiGenerated: boolean;
  choices: Choice[];
}
export interface TeacherQuiz { id: string; title: string; difficulty: Difficulty; status: QuizStatus; questions: Question[]; }
export interface QuestionInput { statement: string; explanation: string | null; choices: { text: string; correct: boolean }[]; }

// ----- Passage du quiz (étudiant, SANS les bonnes réponses) -----
export interface StudentChoice { id: number; text: string; }
export interface StudentQuiz {
  id: number;
  title: string;
  difficulty: Difficulty;
  questions: { id: number; statement: string; imageUrl: string | null; choices: StudentChoice[] }[];
}

// ----- Résultats -----
export interface AttemptSummary { id: number; quizId: number; quizTitle: string; score: number; total: number; grade20: number; submittedAt: string; }
export interface CorrectedQuestion {
  questionId: number;
  statement: string;
  choices: StudentChoice[];
  chosenChoiceId: number | null;
  correctChoiceId: number;
  correct: boolean;
  explanation: string;
}
export interface AttemptResult { summary: AttemptSummary; questions: CorrectedQuestion[]; }

// ----- Tableau de bord (GraphQL) -----
export interface QuizStats {
  quizId: string;
  attemptCount: number;
  averageGrade20: number;
  bestGrade20: number;
  worstGrade20: number;
  distribution: { label: string; count: number }[];
  mostMissed: { questionId: string; statement: string; answered: number; missed: number; missRate: number }[];
}

export const DIFFICULTY_LABELS: Record<Difficulty, string> = { EASY: 'Facile', MEDIUM: 'Moyen', HARD: 'Difficile' };
export const STATUS_LABELS: Record<QuizStatus, string> = {
  GENERATING: 'Génération en cours',
  DRAFT: 'Brouillon à relire',
  PUBLISHED: 'Publié',
  FAILED: 'Échec',
};
