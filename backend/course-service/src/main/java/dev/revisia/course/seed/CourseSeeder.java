package dev.revisia.course.seed;

import dev.revisia.common.storage.FileStorage;
import dev.revisia.common.storage.PlaceholderImages;
import dev.revisia.course.domain.Course;
import dev.revisia.course.repository.CourseRepository;
import dev.revisia.course.service.CourseService;
import dev.revisia.course.service.PdfTextExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 6 cours de démonstration (ids 1..6), répartis entre les enseignants 1..3 de user-service.
 * Les PDF sont générés (PDFBox) puis passent par le MÊME extracteur qu'un vrai dépôt.
 * quiz-service crée ses quiz de démo sur ces ids.
 */
// [EXPLICATION] 6 cours de DÉMO créés au premier démarrage (photosynthèse, système solaire...).
// Le PDF est fabriqué par SimplePdfWriter puis lu par le même extracteur qu'un vrai dépôt.
@Component
public class CourseSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CourseSeeder.class);

    record DemoCourse(long teacherId, String title, String description, List<String> paragraphs) {
    }

    static final List<DemoCourse> COURSES = List.of(
            new DemoCourse(1, "La photosynthèse", "Biologie végétale : comment les plantes produisent leur matière organique.", List.of(
                    "La photosynthèse est le processus par lequel les plantes, les algues et certaines bactéries transforment l'énergie lumineuse en énergie chimique. Elle se déroule principalement dans les feuilles, à l'intérieur des chloroplastes.",
                    "Le pigment responsable de la capture de la lumière est la chlorophylle. Elle absorbe surtout les lumières bleue et rouge et réfléchit le vert, ce qui donne leur couleur aux feuilles.",
                    "L'équation globale est : 6 CO2 + 6 H2O + lumière donne C6H12O6 + 6 O2. La plante absorbe du dioxyde de carbone par les stomates et de l'eau par les racines ; elle produit du glucose et rejette du dioxygène.",
                    "La photosynthèse comporte deux phases. La phase claire, dans les thylakoïdes, dépend directement de la lumière : l'eau est décomposée (photolyse), ce qui libère le dioxygène, et de l'ATP et du NADPH sont produits. La phase sombre, ou cycle de Calvin, a lieu dans le stroma : le CO2 est fixé grâce à l'enzyme RuBisCO et le glucose est synthétisé à partir de l'ATP et du NADPH.",
                    "Les facteurs limitants sont l'intensité lumineuse, la concentration en CO2 et la température. La photosynthèse est à la base de presque toutes les chaînes alimentaires et produit l'essentiel du dioxygène de l'atmosphère.")),
            new DemoCourse(1, "Le système solaire", "Astronomie : le Soleil, les planètes et les petits corps.", List.of(
                    "Le système solaire s'est formé il y a environ 4,6 milliards d'années à partir de l'effondrement d'un nuage de gaz et de poussières. Le Soleil, une étoile naine jaune, concentre plus de 99 % de sa masse.",
                    "Huit planètes tournent autour du Soleil. Les quatre planètes telluriques, rocheuses, sont Mercure, Vénus, la Terre et Mars. Les quatre planètes géantes sont Jupiter et Saturne, géantes gazeuses, puis Uranus et Neptune, géantes de glaces.",
                    "Jupiter est la plus grande planète. Vénus est la plus chaude à cause d'un effet de serre intense. Mars possède le plus haut volcan connu, Olympus Mons. Saturne est célèbre pour ses anneaux composés de glace et de roches.",
                    "Depuis 2006, Pluton est classée planète naine par l'Union astronomique internationale. La ceinture d'astéroïdes se situe entre Mars et Jupiter ; la ceinture de Kuiper au-delà de Neptune.",
                    "La distance moyenne Terre-Soleil, environ 150 millions de kilomètres, définit l'unité astronomique (ua). La lumière du Soleil met environ 8 minutes pour atteindre la Terre.")),
            new DemoCourse(2, "La Révolution française", "Histoire : de la crise de l'Ancien Régime à la fin de la Révolution (1789-1799).", List.of(
                    "En 1789, la France traverse une grave crise financière. Louis XVI convoque les États généraux, qui s'ouvrent le 5 mai 1789 à Versailles. Le 17 juin, les députés du tiers état se proclament Assemblée nationale.",
                    "Le 20 juin 1789, par le serment du Jeu de paume, les députés jurent de ne pas se séparer avant d'avoir donné une constitution à la France. Le 14 juillet 1789, le peuple de Paris prend la Bastille, symbole de l'arbitraire royal.",
                    "Dans la nuit du 4 août 1789, l'Assemblée abolit les privilèges. Le 26 août, elle adopte la Déclaration des droits de l'homme et du citoyen, qui affirme la liberté, l'égalité en droits et la souveraineté de la nation.",
                    "Après la fuite du roi à Varennes en 1791 et l'entrée en guerre, la monarchie est abolie le 21 septembre 1792 et la Première République proclamée. Louis XVI est exécuté le 21 janvier 1793.",
                    "La période de la Terreur (1793-1794) est dominée par le Comité de salut public et Robespierre, exécuté en juillet 1794. Le Directoire gouverne ensuite jusqu'au coup d'État du 18 brumaire an VIII (9 novembre 1799) mené par Napoléon Bonaparte.")),
            new DemoCourse(2, "Les équations du second degré", "Mathématiques : résolution de ax² + bx + c = 0 avec le discriminant.", List.of(
                    "Une équation du second degré s'écrit ax² + bx + c = 0, où a, b et c sont des réels et a est différent de 0. Ses solutions sont appelées racines du trinôme.",
                    "On calcule le discriminant : delta = b² - 4ac. Son signe détermine le nombre de solutions réelles.",
                    "Si delta > 0, l'équation admet deux solutions distinctes : x1 = (-b - racine(delta)) / 2a et x2 = (-b + racine(delta)) / 2a. Si delta = 0, elle admet une solution double : x0 = -b / 2a. Si delta < 0, elle n'admet aucune solution réelle.",
                    "Exemple : x² - 5x + 6 = 0. On a delta = 25 - 24 = 1, donc deux solutions : x1 = 2 et x2 = 3. Leur somme vaut -b/a = 5 et leur produit c/a = 6.",
                    "La courbe de la fonction f(x) = ax² + bx + c est une parabole. Elle est tournée vers le haut si a > 0 et vers le bas si a < 0. Son sommet a pour abscisse -b / 2a.")),
            new DemoCourse(3, "Les réseaux informatiques", "Informatique : modèle TCP/IP, adressage IP et protocoles courants.", List.of(
                    "Un réseau informatique relie des équipements pour échanger des données. Le modèle TCP/IP organise la communication en quatre couches : accès réseau, Internet, transport et application.",
                    "La couche Internet utilise le protocole IP. Une adresse IPv4 est codée sur 32 bits et s'écrit en quatre octets, par exemple 192.168.1.10. IPv6 utilise des adresses de 128 bits pour pallier la pénurie d'adresses IPv4.",
                    "La couche transport propose deux protocoles. TCP est orienté connexion et fiable : il établit une connexion par une poignée de main en trois temps, numérote les segments et retransmet les pertes. UDP est sans connexion et plus rapide, adapté à la vidéo en direct ou aux jeux.",
                    "Le DNS traduit les noms de domaine en adresses IP. Le protocole HTTP, sur le port 80, et sa version sécurisée HTTPS, sur le port 443, servent au Web. Le DHCP attribue automatiquement une adresse IP aux machines.",
                    "Un routeur relie des réseaux différents et choisit le chemin des paquets ; un commutateur (switch) relie les machines d'un même réseau local en utilisant les adresses MAC.")),
            new DemoCourse(3, "La programmation orientée objet", "Informatique : classes, objets, encapsulation, héritage et polymorphisme.", List.of(
                    "La programmation orientée objet (POO) organise un programme en objets qui regroupent des données, les attributs, et des comportements, les méthodes. Une classe est le modèle à partir duquel on crée des objets, appelés instances.",
                    "L'encapsulation consiste à cacher l'état interne d'un objet : les attributs sont privés et on y accède par des méthodes publiques. Cela protège la cohérence des données.",
                    "L'héritage permet à une classe fille de reprendre les attributs et méthodes d'une classe mère et de les spécialiser. En Java, on utilise le mot-clé extends, et une classe ne peut hériter que d'une seule classe.",
                    "Le polymorphisme permet de manipuler des objets de classes différentes à travers un même type. Une méthode redéfinie (override) dans une classe fille est appelée à la place de celle de la classe mère, selon le type réel de l'objet.",
                    "Une interface définit un contrat, une liste de méthodes qu'une classe s'engage à implémenter avec le mot-clé implements. Une classe peut implémenter plusieurs interfaces. Une classe abstraite ne peut pas être instanciée directement.")));

    private final CourseRepository courses;
    private final FileStorage storage;
    private final PdfTextExtractor extractor;

    public CourseSeeder(CourseRepository courses, FileStorage storage, PdfTextExtractor extractor) {
        this.courses = courses;
        this.storage = storage;
        this.extractor = extractor;
    }

    @Override
    @Transactional
    // [EXPLICATION] Exécuté au démarrage ; ne fait rien si la table contient déjà des cours.
    public void run(ApplicationArguments args) {
        if (courses.count() > 0) return;
        int i = 0;
        for (DemoCourse demo : COURSES) {
            byte[] pdf = SimplePdfWriter.write(demo.title(), demo.paragraphs());
            PdfTextExtractor.Extraction extraction = extractor.extract(pdf);
            Course course = new Course(demo.teacherId(), demo.title(), demo.description(),
                    storage.save(CourseService.PDF_FOLDER, pdf, "pdf"), extraction.text(), extraction.pageCount());
            course.setCoverFile(storage.save(CourseService.COVER_FOLDER,
                    PlaceholderImages.png(640, 360, demo.title(), ++i * 3), "png"));
            courses.save(course);
        }
        log.info("Données de test : {} cours créés", COURSES.size());
    }
}
