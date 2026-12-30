/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

package app.ouilearn.core.deck

/**
 * Nouns that French can use with un or une, but hardly does in the first meaning of their card, by the
 * ID of the card. [Articles] shows them with another article. They are still nouns whose gender a
 * learner is asked for, and un or une is still right in a typed answer.
 *
 * A noun that is as usual with un or une in its first meaning isn't here: « un café », « une rancune ».
 * The groups only keep the list readable.
 */
internal object NounsWithoutUn {
    /** « De l'eau », « du beurre ». */
    private val FOOD_AND_DRINKS = ids("""
        barbe-a-papa cassonade creme-fraiche eau-de-vie
        eau-douce eau-minerale fr-ble-noir fr-creme-aigre fr-pain-de-mie
        fr-pain-perdu fr-sucre-glace fr-sucre-roux levure-chimique lx-absinthe-noun lx-ail-noun lx-alcool-noun
        lx-aloyau-noun lx-ambroisie-noun lx-aneth-noun lx-anis-noun lx-avoine-noun lx-babeurre-noun lx-bacon-noun
        lx-barbaque-noun lx-basilic-noun lx-beurre-noun lx-bibine-noun lx-bidoche-noun lx-ble-noun lx-bouffe-noun
        lx-brandy-noun lx-cabernet-noun lx-cabillaud-noun lx-cacao-noun lx-camomille-noun lx-cannelle-noun
        lx-carne-noun lx-cassoulet-noun lx-caviar-noun lx-celeri-noun lx-cervelle-noun lx-champagne-noun
        lx-chantilly-noun lx-charcuterie-noun lx-chardonnay-noun lx-cheddar-noun lx-chili-noun lx-chocolat-noun
        lx-chorizo-noun lx-choucroute-noun lx-ciboulette-noun lx-cidre-noun lx-cognac-noun lx-confiture-noun
        lx-coriandre-noun lx-corned-beef-noun lx-couscous-noun lx-creme-noun lx-cresson-noun lx-cumin-noun
        lx-curry-noun lx-eau-noun lx-estragon-noun lx-farine-noun lx-fenouil-noun lx-friture-noun lx-genievre-noun
        lx-gibier-noun lx-gin-noun lx-gingembre-noun lx-girofle-noun lx-gluten-noun lx-gnole-noun lx-gras-noun
        lx-gruau-noun lx-gruyere-noun lx-guacamole-noun lx-guimauve-noun lx-herbe-noun lx-houmous-noun lx-huile-noun
        lx-hydromel-noun lx-jambon-noun lx-jasmin-noun lx-ketchup-noun lx-kimchi-noun lx-kirsch-noun lx-krill-noun
        lx-lait-noun lx-lard-noun lx-levain-noun lx-levure-noun lx-mache-noun lx-mais-noun lx-malaga-noun
        lx-malt-noun lx-marc-noun lx-margarine-noun lx-marmelade-noun lx-mate-noun lx-mayonnaise-noun
        lx-melasse-noun lx-menthe-noun lx-merlot-noun lx-mezcal-noun lx-mie-noun lx-miel-noun lx-millet-noun
        lx-miso-noun lx-mortadelle-noun lx-moutarde-noun lx-muesli-noun lx-muscade-noun lx-nougat-noun
        lx-nourriture-noun lx-orge-noun lx-origan-noun lx-oseille-noun lx-ouzo-noun lx-pain-noun lx-panade-noun
        lx-paprika-noun lx-parmesan-noun lx-pastis-noun lx-pastrami-noun lx-pepperoni-noun lx-persil-noun
        lx-poivre-noun lx-polenta-noun lx-pop-corn-noun lx-popcorn-noun lx-porridge-noun lx-porto-noun
        lx-quinoa-noun lx-raifort-noun lx-raisin-noun lx-raki-noun lx-reglisse-noun lx-rhubarbe-noun lx-rhum-noun
        lx-ricotta-noun lx-riz-noun lx-rogue-noun lx-romarin-noun lx-roquefort-noun lx-rutabaga-noun lx-safran-noun
        lx-saindoux-noun lx-sake-noun lx-salami-noun lx-salsepareille-noun lx-sangria-noun lx-sarrasin-noun
        lx-sauge-noun lx-saumure-noun lx-schnaps-noun lx-seigle-noun lx-sel-noun lx-semoule-noun lx-sesame-noun
        lx-sirop-noun lx-soja-noun lx-sucre-noun lx-tambouille-noun lx-tapioca-noun lx-taro-noun lx-tequila-noun
        lx-thym-noun lx-tire-noun lx-tofu-noun lx-vanille-noun lx-vermicelle-noun lx-vermouth-noun lx-verveine-noun
        lx-viande-noun lx-vin-noun lx-vinaigre-noun lx-vodka-noun lx-volaille-noun lx-whiskey-noun lx-whisky-noun
        lx-wintergreen-noun lx-xeres-noun mais-eclate mais-souffle neige-fondue pain-grille pate-a-tartiner
        pate-feuilletee pate-sablee qc-ble-d-inde qc-creme-glacee qc-creme-sure qc-fromage-en-grains qc-pain-dore
        qc-pain-tranche qc-poudre-a-pate qc-sloche qc-soya qc-sucre-a-glacer qc-tire-d-erable rose-vin
        sirop-d-erable sucre-en-poudre tp-beurre-d-arachide tp-beurre-de-cacahuete tp-eau-potable
    """)

    /** « De la laine », « de l'or », and what is met as a mass: « du linge », « du gaz ». */
    private val MATERIALS = ids("""
        alcool-de-bois amiante argent-de-poche cristal-de-roche eau-de-javel
        ecran-solaire epate essence-gaz ethene fil-dentaire
        film-alimentaire fr-fioul fr-papier-toilette fr-sopalin fr-taf glycerol heroine-drug liquide-vaisselle
        lx-acajou-noun
        lx-acetate-noun lx-acetone-noun lx-acetylene-noun lx-acier-noun lx-acrylique-noun lx-adenosine-noun
        lx-adrenaline-noun lx-albatre-noun lx-alpaga-noun lx-aluminium-noun lx-ambre-noun lx-amidon-noun
        lx-ammoniac-noun lx-ammonium-noun lx-antigel-noun lx-argent-noun lx-argenterie-noun lx-argile-noun
        lx-argon-noun lx-asphalte-noun lx-atropine-noun lx-azote-noun lx-ballast-noun lx-bave-noun lx-benzene-noun
        lx-betail-noun lx-betel-noun lx-beton-noun lx-bicarbonate-noun lx-bile-noun lx-bitume-noun lx-bla-bla-noun
        lx-blablabla-noun lx-bois-noun lx-bore-noun lx-botox-noun lx-boue-noun lx-bourre-noun lx-bromure-noun
        lx-bronze-noun lx-bruyere-noun lx-butane-noun lx-cachemire-noun lx-cadmium-noun lx-cafeine-noun
        lx-caillasse-noun lx-calcaire-noun lx-calcium-noun lx-cambouis-noun lx-came-noun lx-camelote-noun
        lx-camphre-noun lx-cannabis-noun lx-caoutchouc-noun lx-carbonate-noun lx-carbone-noun lx-carburant-noun
        lx-carbure-noun lx-cartilage-noun lx-cellophane-noun lx-cellulose-noun lx-cendre-noun lx-cesium-noun
        lx-chanvre-noun lx-charabia-noun lx-charbon-noun lx-charpie-noun lx-chatterton-noun lx-chaux-noun
        lx-chique-noun lx-chlore-noun lx-chloroforme-noun lx-chlorure-noun lx-cholesterol-noun lx-chrome-noun
        lx-cigue-noun lx-ciment-noun lx-cirage-noun lx-cire-noun lx-cobalt-noun lx-cocaine-noun lx-codeine-noun
        lx-coke-noun lx-collagene-noun lx-colle-noun lx-compost-noun lx-contreplaque-noun lx-corail-noun
        lx-cortisone-noun lx-coton-noun lx-craie-noun lx-crasse-noun lx-creatinine-noun lx-crin-noun lx-crottin-noun
        lx-cuir-noun lx-cuivre-noun lx-cyanure-noun lx-denim-noun lx-dentelle-noun lx-dentifrice-noun
        lx-deuterium-noun lx-diazepam-noun lx-digitaline-noun lx-dioxine-noun lx-dioxyde-noun lx-dopamine-noun
        lx-dope-noun lx-ebene-noun lx-ecorce-noun lx-ecume-noun lx-electromenager-noun lx-encens-noun lx-encre-noun
        lx-endorphine-noun lx-engrais-noun lx-epinephrine-noun lx-esbroufe-noun lx-essuie-tout-noun lx-etain-noun
        lx-ethanol-noun lx-ether-noun lx-ethylene-noun lx-fange-noun lx-fentanyl-noun lx-fer-noun lx-ferraille-noun
        lx-fiel-noun lx-flouze-noun lx-fluor-noun lx-foin-noun lx-formaldehyde-noun lx-formol-noun lx-fourrage-noun
        lx-foutre-noun lx-freon-noun lx-fret-noun lx-fretin-noun lx-fric-noun lx-fructose-noun lx-fumee-noun
        lx-fumier-noun lx-gadoue-noun lx-gasoil-noun lx-gaz-noun lx-gaze-noun lx-gazole-noun lx-gelatine-noun
        lx-ginseng-noun lx-glaise-noun lx-glu-noun lx-glucose-noun lx-glycerine-noun lx-goudron-noun lx-grabuge-noun
        lx-graisse-noun lx-granit-noun lx-granite-noun lx-graphite-noun lx-gravier-noun lx-gres-noun lx-gringue-noun
        lx-guano-noun lx-gui-noun lx-gypse-noun lx-hasch-noun lx-haschich-noun lx-helium-noun lx-hemoglobine-noun
        lx-henne-noun lx-heparine-noun lx-houx-noun lx-humus-noun lx-hydrate-noun lx-hydrogene-noun
        lx-hydroxyde-noun lx-ibuprofene-noun lx-indigo-noun lx-inox-noun lx-insuline-noun lx-interferon-noun
        lx-iode-noun lx-ivoire-noun lx-ivraie-noun lx-jade-noun lx-japon-noun lx-javel-noun lx-jugeote-noun
        lx-jute-noun lx-kerosene-noun lx-ketamine-noun lx-kevlar-noun lx-krypton-noun lx-lactose-noun lx-laine-noun
        lx-laiton-noun lx-latex-noun lx-laudanum-noun lx-lavande-noun lx-lave-noun lx-leche-vitrine-noun
        lx-lessive-noun lx-lest-noun lx-lichen-noun lx-lidocaine-noun lx-liege-noun lx-lierre-noun lx-limon-noun
        lx-lin-noun lx-linge-noun lx-lingerie-noun lx-lino-noun lx-lithium-noun lx-luzerne-noun lx-lycra-noun
        lx-macadam-noun lx-macrame-noun lx-magnesium-noun lx-manganese-noun lx-mannitol-noun lx-maquillage-noun
        lx-marbre-noun lx-marijuana-noun lx-mascara-noun lx-mastic-noun lx-materiel-noun lx-matos-noun
        lx-mazout-noun lx-menthol-noun lx-mercure-noun lx-mescaline-noun lx-methadone-noun lx-methamphetamine-noun
        lx-methane-noun lx-methanol-noun lx-mica-noun lx-minerai-noun lx-mitraille-noun lx-mobilier-noun
        lx-moelle-noun lx-moisi-noun lx-monoxyde-noun lx-morphine-noun lx-mort-aux-rats-noun lx-morve-noun
        lx-mucus-noun lx-muguet-noun lx-musc-noun lx-myrrhe-noun lx-nacre-noun lx-napalm-noun lx-naphtaline-noun
        lx-nicotine-noun lx-nitrate-noun lx-nitrogene-noun lx-nitroglycerine-noun lx-nylon-noun lx-ocytocine-noun
        lx-opium-noun lx-osier-noun lx-oxygene-noun lx-ozone-noun lx-pacotille-noun lx-paddy-noun lx-paille-noun
        lx-palladium-noun lx-papier-noun lx-paracetamol-noun lx-patchouli-noun lx-penicilline-noun lx-peroxyde-noun
        lx-petrole-noun lx-phosphate-noun lx-phosphore-noun lx-pipi-noun lx-pisse-noun lx-plancton-noun
        lx-plastic-noun lx-plastique-noun lx-platre-noun lx-plexiglas-noun lx-plomb-noun lx-plutonium-noun
        lx-pognon-noun lx-pollen-noun lx-polonium-noun lx-polyester-noun lx-polystyrene-noun lx-porcelaine-noun
        lx-potassium-noun lx-poudre-noun lx-poussiere-noun lx-propane-noun lx-pulpe-noun lx-purin-noun
        lx-quartz-noun lx-quinine-noun lx-radium-noun lx-radon-noun lx-resine-noun lx-roc-noun lx-rouille-noun
        lx-sable-noun lx-salive-noun lx-salpetre-noun lx-sang-noun lx-santal-noun lx-satin-noun lx-schiste-noun
        lx-sciure-noun lx-scopolamine-noun lx-semence-noun lx-serotonine-noun lx-seve-noun lx-shit-noun
        lx-silice-noun lx-silicium-noun lx-silicone-noun lx-sodium-noun lx-soie-noun lx-soude-noun lx-soufre-noun
        lx-sperme-noun lx-strass-noun lx-strychnine-noun lx-sueur-noun lx-suie-noun lx-sulfure-noun lx-sumac-noun
        lx-surplace-noun lx-tabac-noun lx-taffetas-noun lx-tain-noun lx-talc-noun lx-tchatche-noun lx-teck-noun
        lx-teflon-noun lx-terebenthine-noun lx-terreau-noun lx-testosterone-noun lx-thallium-noun lx-thermite-noun
        lx-tintouin-noun lx-titane-noun lx-tole-noun lx-toner-noun lx-tourbe-noun lx-transpiration-noun
        lx-tulle-noun lx-tungstene-noun lx-tweed-noun lx-uranium-noun lx-urine-noun lx-vapeur-noun lx-vaseline-noun
        lx-vegetation-noun lx-velcro-noun lx-velours-noun lx-venin-noun lx-verdure-noun lx-vermine-noun
        lx-verrerie-noun lx-vinyle-noun lx-vitriol-noun lx-vomi-noun lx-zinc-noun methanal or-metal
        papier-d-aluminium papier-de-verre papier-hygienique qc-acetaminophene qc-argent-comptant qc-boucane
        qc-huile-de-chauffage qc-papier-de-toilette qc-papier-sable qc-pate-a-dents qc-savon-a-vaisselle
        qc-soie-dentaire qc-styromousse ruban-adhesif soude-caustique
        temps-libre tp-creme-solaire tp-paperasse vernis-a-ongles
    """)

    /** « Le tennis », « l'équitation », with dances, music, and pastimes. */
    private val SPORTS_AND_GAMES = ids("""
        course-a-pied education-physique fr-baby-sitting fr-chifoumi fr-eps fr-tir-a-la-corde hockey-sur-glace
        lx-aerobic-noun lx-alpinisme-noun lx-athletisme-noun lx-auto-stop-noun lx-baccara-noun lx-backgammon-noun
        lx-badminton-noun lx-baseball-noun lx-basket-ball-noun lx-basket-noun lx-belote-noun lx-billard-noun
        lx-bingo-noun lx-blues-noun lx-bobsleigh-noun lx-bowling-noun lx-boxe-noun lx-breakdance-noun lx-bridge-noun
        lx-capoeira-noun lx-catch-noun lx-chasse-noun lx-coloriage-noun lx-country-noun lx-crawl-noun
        lx-cricket-noun lx-croquet-noun lx-curling-noun lx-cyclisme-noun lx-dance-noun lx-disco-noun lx-electro-noun
        lx-equitation-noun lx-escrime-noun lx-fitness-noun lx-flamenco-noun lx-folk-noun lx-foot-noun
        lx-football-noun lx-glisse-noun lx-golf-noun lx-gospel-noun lx-grunge-noun lx-gymnastique-noun lx-hand-noun
        lx-handball-noun lx-hockey-noun lx-jazz-noun lx-jonglage-noun lx-judo-noun lx-jumping-noun lx-karate-noun
        lx-karting-noun lx-kendo-noun lx-kung-fu-noun lx-lacrosse-noun lx-lecture-noun lx-loto-noun lx-mah-jong-noun
        lx-marelle-noun lx-mikado-noun lx-muscu-noun lx-nage-noun lx-natation-noun lx-paintball-noun
        lx-parachutisme-noun lx-patinage-noun lx-ping-pong-noun lx-plongee-noun lx-poker-noun lx-pop-noun
        lx-rafting-noun lx-rap-noun lx-reggae-noun lx-rock-noun lx-rugby-noun lx-rumba-noun lx-running-noun
        lx-salsa-noun lx-samba-noun lx-scrabble-noun lx-shopping-noun lx-slam-noun lx-smurf-noun lx-soccer-noun
        lx-softball-noun lx-soul-noun lx-squash-noun lx-stock-car-noun lx-sumo-noun lx-surf-noun lx-swing-noun
        lx-taekwondo-noun lx-tango-noun lx-techno-noun lx-tennis-noun lx-tourisme-noun lx-twist-noun
        lx-ventriloquie-noun lx-volley-ball-noun lx-volley-noun lx-voltige-noun lx-yoga-noun parapente petanque
        qc-balle-molle qc-ballon-panier qc-ballon-volant qc-magasinage qc-soccer-de-table qc-souque-a-la-corde
        qc-tic-tac-toe qc-tir-au-poignet saut-a-l-elastique ski-de-fond surf-des-neiges tennis-de-table tir-a-l-arc
        tp-bricolage tp-jardinage tp-musculation
    """)

    /** « La chimie », « l'informatique ». */
    private val SUBJECTS = ids("""
        compta demographie etymologie fr-histoire-geo
        fr-kinesitherapie geopolitique langue-des-signes lx-acoustique-noun
        lx-acupuncture-noun lx-aerodynamique-noun lx-aeronautique-noun lx-agriculture-noun lx-alchimie-noun
        lx-algebre-noun lx-anthropologie-noun lx-archeologie-noun lx-architecture-noun lx-arithmetique-noun
        lx-aromatherapie-noun lx-art-noun lx-astrologie-noun lx-astronomie-noun lx-astrophysique-noun
        lx-balistique-noun lx-biochimie-noun lx-biologie-noun lx-biotechnologie-noun lx-botanique-noun
        lx-braille-noun lx-calligraphie-noun lx-cardiologie-noun lx-cartographie-noun lx-chimie-noun
        lx-chirurgie-noun lx-comptabilite-noun lx-conjugaison-noun lx-cosmetologie-noun lx-cosmologie-noun
        lx-couture-noun lx-criminologie-noun lx-cryogenie-noun lx-cryptographie-noun lx-deontologie-noun
        lx-design-noun lx-dialectique-noun lx-divination-noun lx-entomologie-noun lx-ethique-noun
        lx-gastronomie-noun lx-genealogie-noun lx-geo-noun lx-geologie-noun lx-geometrie-noun lx-grammaire-noun
        lx-graphisme-noun lx-gynecologie-noun lx-horticulture-noun lx-hydraulique-noun lx-informatique-noun
        lx-ingenierie-noun lx-journalisme-noun lx-linguistique-noun lx-litterature-noun lx-logique-noun
        lx-logistique-noun lx-maconnerie-noun lx-magie-noun lx-marketing-noun lx-mecanique-noun lx-medecine-noun
        lx-menuiserie-noun lx-metallurgie-noun lx-metaphysique-noun lx-meteorologie-noun lx-morale-noun
        lx-morphologie-noun lx-musique-noun lx-mythologie-noun lx-nanotechnologie-noun lx-neurochirurgie-noun
        lx-neurologie-noun lx-neuroscience-noun lx-obstetrique-noun lx-oncologie-noun lx-orthographe-noun
        lx-orthopedie-noun lx-paleontologie-noun lx-parapsychologie-noun lx-pedagogie-noun lx-pediatrie-noun
        lx-pharmacologie-noun lx-philosophie-noun lx-physiologie-noun lx-physiotherapie-noun lx-plomberie-noun
        lx-poesie-noun lx-ponctuation-noun lx-prehistoire-noun lx-prose-noun lx-psychanalyse-noun
        lx-psychiatrie-noun lx-psychologie-noun lx-radiologie-noun lx-rhetorique-noun lx-semantique-noun
        lx-sociologie-noun lx-syntaxe-noun lx-taxidermie-noun lx-telemarketing-noun lx-telephonie-noun
        lx-theologie-noun lx-thermodynamique-noun lx-tomographie-noun lx-topographie-noun lx-toxicologie-noun
        lx-traumatologie-noun lx-trigonometrie-noun lx-typographie-noun lx-urbanisme-noun lx-urologie-noun
        lx-victimologie-noun lx-vocabulaire-noun lx-voyance-noun lx-zoologie-noun mercatique philo phonetique
        qc-infonuagique robotique sorcellerie thanatopraxie tp-ecologie tp-geographie trigo
    """)

    /** « Le sida », « la santé », with the body. */
    private val HEALTH = ids("""
        chirurgie-esthetique deprime ethylisme fr-palu
        lx-acne-noun lx-agonie-noun lx-agoraphobie-noun lx-alcoolemie-noun
        lx-alcoolisme-noun lx-allaitement-noun lx-amnesie-noun lx-anatomie-noun lx-anorexie-noun lx-aorte-noun
        lx-apathie-noun lx-aphasie-noun lx-arthrose-noun lx-asthme-noun lx-autisme-noun lx-automutilation-noun
        lx-bien-etre-noun lx-botulisme-noun lx-bouche-a-bouche-noun lx-boulimie-noun lx-calvitie-noun
        lx-catatonie-noun lx-cecite-noun lx-cellulite-noun lx-chair-noun lx-chimio-noun lx-chimiotherapie-noun
        lx-cholera-noun lx-cicatrisation-noun lx-claustrophobie-noun lx-coma-noun lx-constipation-noun
        lx-contraception-noun lx-coqueluche-noun lx-demence-noun lx-derme-noun lx-deshydratation-noun
        lx-diabete-noun lx-diarrhee-noun lx-digestion-noun lx-diphterie-noun lx-dysenterie-noun lx-dyslexie-noun
        lx-epilepsie-noun lx-gale-noun lx-gangrene-noun lx-glycemie-noun lx-gonorrhee-noun lx-hygiene-noun
        lx-hyperactivite-noun lx-hypertension-noun lx-hypnose-noun lx-hypnotisme-noun lx-hypophyse-noun
        lx-hypothalamus-noun lx-hypothermie-noun lx-hypoxie-noun lx-hysterie-noun lx-immunite-noun
        lx-inconscient-noun lx-incontinence-noun lx-infertilite-noun lx-jaunisse-noun lx-lepre-noun lx-libido-noun
        lx-malaria-noun lx-malnutrition-noun lx-menopause-noun lx-menstruation-noun lx-metabolisme-noun
        lx-motricite-noun lx-mucoviscidose-noun lx-mutisme-noun lx-myocarde-noun lx-narcolepsie-noun lx-obesite-noun
        lx-odorat-noun lx-osmose-noun lx-osteoporose-noun lx-ouie-noun lx-ovulation-noun lx-paludisme-noun
        lx-paranoia-noun lx-peste-noun lx-photosynthese-noun lx-psyche-noun lx-psychisme-noun lx-puberte-noun
        lx-radiotherapie-noun lx-rage-noun lx-rea-noun lx-reanimation-noun lx-respiration-noun lx-rougeole-noun
        lx-sante-noun lx-schizophrenie-noun lx-sclerose-noun lx-scorbut-noun lx-sexe-noun lx-sexualite-noun
        lx-somnambulisme-noun lx-stress-noun lx-subconscient-noun lx-sudation-noun lx-surdite-noun lx-surmenage-noun
        lx-surpoids-noun lx-syphilis-noun lx-tabagisme-noun lx-tetanos-noun lx-tonus-noun lx-toucher-noun
        lx-tournis-noun lx-toxicomanie-noun lx-tuberculose-noun lx-typhoide-noun lx-typhus-noun lx-urticaire-noun
        lx-vaccination-noun lx-varicelle-noun lx-variole-noun lx-verole-noun lx-vertige-noun lx-yang-noun
        lx-yin-noun mal-de-mer mal-etre olfaction petite-verole sida tp-sante-mentale tp-tension-arterielle
    """)

    /** « Le soleil », « la neige », « le lendemain », « l'enfance ». */
    private val NATURE_AND_TIME = ids("""
        apogee biodiversite haute-mer heure-avancee heure-d-ete impesanteur lever-du-jour lx-adolescence-noun
        lx-age-noun lx-antiquite-noun lx-apesanteur-noun lx-arriere-noun lx-au-dela-noun lx-aube-noun lx-aurore-noun
        lx-avant-noun lx-avenir-noun lx-azur-noun lx-banquise-noun lx-bas-noun lx-brouillard-noun lx-brousse-noun
        lx-bruine-noun lx-brume-noun lx-careme-noun lx-centre-ville-noun lx-chaleur-noun lx-chinook-noun
        lx-ciel-noun lx-cosmos-noun lx-crepuscule-noun lx-cyberespace-noun lx-dedans-noun lx-degel-noun
        lx-dehors-noun lx-dessous-noun lx-dessus-noun lx-droite-noun lx-electricite-noun lx-enfance-noun
        lx-enfer-noun lx-equateur-noun lx-espace-temps-noun lx-eternite-noun lx-exterieur-noun lx-fin-noun
        lx-firmament-noun lx-flore-noun lx-foudre-noun lx-froid-noun lx-futur-noun lx-gauche-noun lx-gel-noun
        lx-givre-noun lx-gravitation-noun lx-houle-noun lx-humidite-noun lx-hyperespace-noun lx-infini-noun
        lx-interieur-noun lx-jeunesse-noun lx-lendemain-noun lx-lever-noun lx-littoral-noun lx-lumiere-noun
        lx-lune-noun lx-magnetisme-noun lx-maquis-noun lx-mer-noun lx-meteo-noun lx-monde-noun lx-mort-noun
        lx-mousson-noun lx-nature-noun lx-neant-noun lx-neige-noun lx-nirvana-noun lx-obscurite-noun lx-oree-noun
        lx-paradis-noun lx-passe-noun lx-penombre-noun lx-peripherie-noun lx-pesanteur-noun lx-pluie-noun
        lx-present-noun lx-purgatoire-noun lx-radioactivite-noun lx-ramadan-noun lx-rentree-noun
        lx-rez-de-chaussee-noun lx-rosee-noun lx-roulis-noun lx-sabbat-noun lx-shabbat-noun lx-smog-noun
        lx-soleil-noun lx-stratosphere-noun lx-surlendemain-noun lx-tarmac-noun lx-temps-noun lx-terre-noun
        lx-univers-noun lx-veille-noun lx-vent-noun lx-vie-noun lx-vieillesse-noun lx-zenith-noun lx-zodiaque-noun
        maree-basse maree-haute orient point-du-jour qc-brunante qc-semaine-de-relache qc-temps-des-fetes
        qc-temps-des-sucres tombee-de-la-nuit tp-grele tp-secheresse tp-verglas troisieme-age
    """)

    /** « La police », « le chômage », « l'économie ». */
    private val SOCIETY = ids("""
        assurance-maladie bilinguisme changement-climatique colonialisme effet-de-serre etat-civil fiscalite
        fr-assurance-chomage fr-jt fr-rsa fr-sans-abrisme
        fr-smic francophonie laicite legitime-defense lx-absenteisme-noun
        lx-activisme-noun lx-actu-noun lx-actualite-noun lx-altruisme-noun lx-amateurisme-noun lx-anarchie-noun
        lx-anonymat-noun lx-antisemitisme-noun lx-apartheid-noun lx-aristocratie-noun lx-artillerie-noun
        lx-artisanat-noun lx-atheisme-noun lx-audimat-noun lx-banditisme-noun lx-benevolat-noun lx-bouddhisme-noun
        lx-bourgeoisie-noun lx-box-office-noun lx-bureaucratie-noun lx-cannibalisme-noun lx-capitalisme-noun
        lx-catholicisme-noun lx-cavalerie-noun lx-chevalerie-noun lx-chomage-noun lx-chretiente-noun
        lx-christianisme-noun lx-cine-noun lx-cinoche-noun lx-citoyennete-noun lx-civisme-noun lx-clerge-noun
        lx-cloud-noun lx-commerce-noun lx-communisme-noun lx-conformisme-noun lx-contre-terrorisme-noun
        lx-contrebande-noun lx-criminalite-noun lx-cueillette-noun lx-culture-noun lx-curie-noun lx-cynisme-noun
        lx-dalai-lama-noun lx-darwinisme-noun lx-delinquance-noun lx-democratie-noun lx-diplomatie-noun
        lx-djihad-noun lx-douane-noun lx-dynamisme-noun lx-echangisme-noun lx-economie-noun lx-embauche-noun
        lx-erotisme-noun lx-esclavage-noun lx-esclavagisme-noun lx-exhibitionnisme-noun lx-exotisme-noun
        lx-export-noun lx-extremisme-noun lx-fanatisme-noun lx-fantasy-noun lx-fascisme-noun lx-favoritisme-noun
        lx-feminisme-noun lx-fetichisme-noun lx-finance-noun lx-folklore-noun lx-gendarmerie-noun
        lx-gouvernance-noun lx-homophobie-noun lx-humanisme-noun lx-idealisme-noun lx-immobilier-noun
        lx-imperialisme-noun lx-import-export-noun lx-import-noun lx-inceste-noun lx-individualisme-noun
        lx-industrie-noun lx-infanterie-noun lx-inquisition-noun lx-intendance-noun lx-islam-noun lx-judaisme-noun
        lx-jurisprudence-noun lx-justice-noun lx-liberalisme-noun lx-libre-echange-noun lx-machisme-noun
        lx-mafia-noun lx-magistrature-noun lx-main-d-oeuvre-noun lx-mannequinat-noun lx-marine-noun lx-marxisme-noun
        lx-materialisme-noun lx-metro-noun lx-monogamie-noun lx-mysticisme-noun lx-narcissisme-noun
        lx-nationalisme-noun lx-nazisme-noun lx-necrophilie-noun lx-negoce-noun lx-nepotisme-noun lx-noblesse-noun
        lx-occultisme-noun lx-optimisme-noun lx-paix-noun lx-papaute-noun lx-pape-noun lx-patriarcat-noun
        lx-patrie-noun lx-patriotisme-noun lx-pedophilie-noun lx-pegre-noun lx-personnel-noun lx-pessimisme-noun
        lx-piraterie-noun lx-plebe-noun lx-police-noun lx-politique-noun lx-polygamie-noun lx-porno-noun
        lx-pornographie-noun lx-pragmatisme-noun lx-presidence-noun lx-presse-noun lx-pretrise-noun
        lx-professionnalisme-noun lx-proletariat-noun lx-propagande-noun lx-prostitution-noun lx-proxenetisme-noun
        lx-public-noun lx-racisme-noun lx-realisme-noun lx-romantisme-noun lx-royaute-noun lx-sadisme-noun
        lx-satanisme-noun lx-scepticisme-noun lx-science-fiction-noun lx-scientologie-noun lx-secourisme-noun
        lx-secu-noun lx-sentimentalisme-noun lx-sexisme-noun lx-snobisme-noun lx-socialisme-noun lx-sodomie-noun
        lx-solidarite-noun lx-spiritisme-noun lx-streaming-noun lx-stylisme-noun lx-symbolisme-noun
        lx-telerealite-noun lx-terreur-noun lx-terrorisme-noun lx-tiers-monde-noun lx-torture-noun
        lx-tresorerie-noun lx-tutorat-noun lx-vampirisme-noun lx-vandalisme-noun lx-vice-presidence-noun
        lx-voirie-noun lx-volontariat-noun lx-voyeurisme-noun matriarcat national-socialisme onanisme peine-capitale
        populisme presenteisme qc-aide-sociale qc-assurance-emploi salut-salvation spiritualisme tp-cout-de-la-vie
        tp-crise-du-logement tp-developpement-durable tp-fonction-publique tp-inflation tp-neutralite-carbone
        tp-pouvoir-d-achat tp-rechauffement-climatique tp-salaire-minimum tp-sobriete-energetique tp-teletravail
        tp-transition-energetique tp-wifi
    """)

    /** « La peur », « le courage », « l'importance ». */
    private val FEELINGS_AND_QUALITIES = ids("""
        accessibilite anthropophagie apatridie bagou bientraitance
        bon-sens cate confiance-en-soi convivialite couardise
        demie-noun desesperance flamboyance gratuite hardiesse heterosexualite impudeur inhospitalite intemperance
        intransigeance intrepidite invulnerabilite lx-abondance-noun lx-abstinence-noun lx-acidite-noun
        lx-acuite-noun lx-adversite-noun lx-affluence-noun lx-agilite-noun lx-agressivite-noun lx-aisance-noun
        lx-aise-noun lx-allegresse-noun lx-amabilite-noun lx-ambivalence-noun lx-amertume-noun lx-amour-noun
        lx-amour-propre-noun lx-ampleur-noun lx-anxiete-noun lx-aplomb-noun lx-appartenance-noun lx-ardeur-noun
        lx-arrogance-noun lx-assiduite-noun lx-assistance-noun lx-audace-noun lx-austerite-noun lx-authenticite-noun
        lx-autonomie-noun lx-avarice-noun lx-avidite-noun lx-baise-noun lx-baraka-noun lx-barbarie-noun
        lx-beatitude-noun lx-beaute-noun lx-bienfaisance-noun lx-bienseance-noun lx-bienveillance-noun
        lx-blancheur-noun lx-bonheur-noun lx-bonte-noun lx-bougeotte-noun lx-brillance-noun lx-brutalite-noun
        lx-camaraderie-noun lx-candeur-noun lx-captivite-noun lx-causalite-noun lx-chance-noun lx-chaos-noun
        lx-charisme-noun lx-charite-noun lx-chastete-noun lx-civilite-noun lx-clairvoyance-noun
        lx-clandestinite-noun lx-clarte-noun lx-clemence-noun lx-coexistence-noun lx-colere-noun
        lx-compatibilite-noun lx-competitivite-noun lx-complaisance-noun lx-complexite-noun lx-complicite-noun
        lx-concurrence-noun lx-condescendance-noun lx-confiance-noun lx-confidentialite-noun lx-conformite-noun
        lx-confort-noun lx-consanguinite-noun lx-conscience-noun lx-constance-noun lx-continuite-noun
        lx-convoitise-noun lx-copropriete-noun lx-coquetterie-noun lx-courage-noun lx-courroux-noun
        lx-courtoisie-noun lx-creativite-noun lx-credibilite-noun lx-credulite-noun lx-croissance-noun
        lx-cruaute-noun lx-culot-noun lx-culpabilite-noun lx-cupidite-noun lx-curiosite-noun lx-dangerosite-noun
        lx-debilite-noun lx-decadence-noun lx-decence-noun lx-decheance-noun lx-dedain-noun lx-defiance-noun
        lx-degout-noun lx-delicatesse-noun lx-delivrance-noun lx-deloyaute-noun lx-dependance-noun lx-desarroi-noun
        lx-desespoir-noun lx-deshonneur-noun lx-desobeissance-noun lx-desordre-noun lx-detresse-noun
        lx-dexterite-noun lx-dignite-noun lx-disgrace-noun lx-disponibilite-noun lx-dissidence-noun
        lx-diversite-noun lx-dominance-noun lx-douceur-noun lx-dualite-noun lx-duplicite-noun lx-durete-noun
        lx-ebriete-noun lx-efficacite-noun lx-effroi-noun lx-egalite-noun lx-egoisme-noun lx-elasticite-noun
        lx-elegance-noun lx-eloquence-noun lx-emergence-noun lx-empathie-noun lx-endurance-noun lx-energie-noun
        lx-ennui-noun lx-enthousiasme-noun lx-entrain-noun lx-entropie-noun lx-epouvante-noun lx-equite-noun
        lx-esperance-noun lx-estime-noun lx-etancheite-noun lx-etroitesse-noun lx-euphorie-noun lx-exactitude-noun
        lx-excellence-noun lx-excentricite-noun lx-existence-noun lx-exuberance-noun lx-faim-noun lx-fair-play-noun
        lx-familiarite-noun lx-faste-noun lx-fatalite-noun lx-fatigue-noun lx-faussete-noun lx-fecondite-noun
        lx-felicite-noun lx-feminite-noun lx-fermete-noun lx-ferocite-noun lx-fertilite-noun lx-ferveur-noun
        lx-fiabilite-noun lx-fidelite-noun lx-fierte-noun lx-finesse-noun lx-flegme-noun lx-flemme-noun
        lx-flexibilite-noun lx-fluidite-noun lx-foi-noun lx-folie-noun lx-force-noun lx-fougue-noun
        lx-fourberie-noun lx-fragilite-noun lx-fraicheur-noun lx-franc-parler-noun lx-fraternite-noun
        lx-frivolite-noun lx-froideur-noun lx-frousse-noun lx-fureur-noun lx-futilite-noun lx-gaiete-noun
        lx-galanterie-noun lx-generosite-noun lx-gentillesse-noun lx-glamour-noun lx-gloire-noun lx-gourmandise-noun
        lx-grace-noun lx-grandeur-noun lx-gratitude-noun lx-gravite-noun lx-grogne-noun lx-guigne-noun
        lx-habilete-noun lx-haine-noun lx-hargne-noun lx-harmonie-noun lx-heredite-noun lx-heroisme-noun
        lx-hilarite-noun lx-homosexualite-noun lx-honnetete-noun lx-honneur-noun lx-honte-noun lx-hospitalite-noun
        lx-hostilite-noun lx-hotellerie-noun lx-humanite-noun lx-humilite-noun lx-humour-noun lx-hypocrisie-noun
        lx-ignominie-noun lx-ignorance-noun lx-illegalite-noun lx-imbecillite-noun lx-immaturite-noun
        lx-immensite-noun lx-imminence-noun lx-immobilite-noun lx-immoralite-noun lx-immortalite-noun
        lx-impartialite-noun lx-impatience-noun lx-impertinence-noun lx-impolitesse-noun lx-importance-noun
        lx-impudence-noun lx-impuissance-noun lx-impulsivite-noun lx-impunite-noun lx-inactivite-noun
        lx-incompetence-noun lx-inconfort-noun lx-inconscience-noun lx-incredulite-noun lx-indecence-noun
        lx-independance-noun lx-indifference-noun lx-indignite-noun lx-indiscipline-noun lx-individualite-noun
        lx-indulgence-noun lx-inefficacite-noun lx-inertie-noun lx-inexperience-noun lx-inferiorite-noun
        lx-infortune-noun lx-ingeniosite-noun lx-ingratitude-noun lx-inhumanite-noun lx-inimitie-noun
        lx-iniquite-noun lx-innocence-noun lx-insecurite-noun lx-insensibilite-noun lx-insistance-noun
        lx-insolence-noun lx-insouciance-noun lx-instabilite-noun lx-integralite-noun lx-integrite-noun
        lx-intellect-noun lx-intelligence-noun lx-intensite-noun lx-intermittence-noun lx-intimite-noun
        lx-intolerance-noun lx-inutilite-noun lx-invalidite-noun lx-invincibilite-noun lx-invisibilite-noun
        lx-ironie-noun lx-irrespect-noun lx-irresponsabilite-noun lx-irritabilite-noun lx-ivresse-noun
        lx-jalousie-noun lx-joie-noun lx-jouissance-noun lx-justesse-noun lx-labeur-noun lx-lachete-noun
        lx-laideur-noun lx-lassitude-noun lx-legalite-noun lx-legerete-noun lx-legitimite-noun lx-lenteur-noun
        lx-lethargie-noun lx-liberte-noun lx-lie-noun lx-liquidite-noun lx-lividite-noun lx-longevite-noun
        lx-loyaute-noun lx-lucidite-noun lx-luminosite-noun lx-luxe-noun lx-magnificence-noun lx-maintenance-noun
        lx-majeste-noun lx-malchance-noun lx-malhonnetete-noun lx-malice-noun lx-maltraitance-noun
        lx-malveillance-noun lx-masculinite-noun lx-maturite-noun lx-mediocrite-noun lx-medisance-noun
        lx-mefiance-noun lx-melancolie-noun lx-mendicite-noun lx-mepris-noun lx-mesquinerie-noun lx-minceur-noun
        lx-minutie-noun lx-misere-noun lx-misericorde-noun lx-mobilite-noun lx-modernite-noun lx-modestie-noun
        lx-moitie-noun lx-mondanite-noun lx-monotonie-noun lx-moral-noun lx-moralite-noun lx-morosite-noun
        lx-mortalite-noun lx-mouise-noun lx-multipropriete-noun lx-naivete-noun lx-nativite-noun lx-negativite-noun
        lx-nervosite-noun lx-neutralite-noun lx-noirceur-noun lx-non-violence-noun lx-normalite-noun
        lx-nostalgie-noun lx-notoriete-noun lx-nudite-noun lx-nullite-noun lx-obeissance-noun lx-objectivite-noun
        lx-obligeance-noun lx-oisivete-noun lx-opulence-noun lx-orgueil-noun lx-originalite-noun lx-outrance-noun
        lx-paleur-noun lx-panique-noun lx-paperasserie-noun lx-pardon-noun lx-parente-noun lx-paresse-noun
        lx-parite-noun lx-passivite-noun lx-paternite-noun lx-patience-noun lx-pauvrete-noun lx-perfidie-noun
        lx-perpetuite-noun lx-perseverance-noun lx-persistance-noun lx-perspicacite-noun lx-pertinence-noun
        lx-perversite-noun lx-petoche-noun lx-peur-noun lx-philanthropie-noun lx-piete-noun lx-pilosite-noun
        lx-pitie-noun lx-plenitude-noun lx-poisse-noun lx-polarite-noun lx-politesse-noun lx-ponctualite-noun
        lx-popularite-noun lx-positivite-noun lx-posterite-noun lx-presence-noun lx-prestance-noun lx-prestige-noun
        lx-prevoyance-noun lx-primeur-noun lx-productivite-noun lx-profondeur-noun lx-promiscuite-noun
        lx-proprete-noun lx-prosperite-noun lx-providence-noun lx-proximite-noun lx-prudence-noun lx-pudeur-noun
        lx-puissance-noun lx-purete-noun lx-quietude-noun lx-quintessence-noun lx-raideur-noun lx-rancoeur-noun
        lx-rapidite-noun lx-rarete-noun lx-rationalite-noun lx-realite-noun lx-reciprocite-noun
        lx-reconnaissance-noun lx-regularite-noun lx-relativite-noun lx-renom-noun lx-rentabilite-noun
        lx-repentance-noun lx-repentir-noun lx-repos-noun lx-resistance-noun lx-respect-noun lx-respectabilite-noun
        lx-richesse-noun lx-rigidite-noun lx-rigueur-noun lx-rousseur-noun lx-rudesse-noun lx-sagesse-noun
        lx-saintete-noun lx-salete-noun lx-sang-froid-noun lx-sans-gene-noun lx-sauvagerie-noun lx-savoir-vivre-noun
        lx-scolarite-noun lx-securite-noun lx-sensibilite-noun lx-sensiblerie-noun lx-sensualite-noun
        lx-sentimentalite-noun lx-serenite-noun lx-servitude-noun lx-severite-noun lx-silence-noun
        lx-simplicite-noun lx-sincerite-noun lx-sobriete-noun lx-sociabilite-noun lx-soif-noun lx-solidite-noun
        lx-solitude-noun lx-sollicitude-noun lx-solvabilite-noun lx-sommeil-noun lx-somnolence-noun lx-sororite-noun
        lx-souplesse-noun lx-souverainete-noun lx-spiritualite-noun lx-splendeur-noun lx-spontaneite-noun
        lx-stabilite-noun lx-sterilite-noun lx-stupeur-noun lx-stupidite-noun lx-subsistance-noun lx-suffisance-noun
        lx-superiorite-noun lx-suprematie-noun lx-surete-noun lx-surveillance-noun lx-survie-noun lx-suspense-noun
        lx-symetrie-noun lx-sympathie-noun lx-tact-noun lx-telekinesie-noun lx-telepathie-noun lx-temerite-noun
        lx-temperance-noun lx-tenacite-noun lx-tendresse-noun lx-timidite-noun lx-tolerance-noun lx-torpeur-noun
        lx-totalite-noun lx-toupet-noun lx-toxicite-noun lx-trac-noun lx-tranquillite-noun lx-transparence-noun
        lx-tristesse-noun lx-trouille-noun lx-turbulence-noun lx-tyrannie-noun lx-unanimite-noun lx-utilite-noun
        lx-vaillance-noun lx-validite-noun lx-vanite-noun lx-vantardise-noun lx-velocite-noun lx-veracite-noun
        lx-verve-noun lx-viabilite-noun lx-videosurveillance-noun lx-vigilance-noun lx-vigueur-noun lx-violence-noun
        lx-virginite-noun lx-virilite-noun lx-visibilite-noun lx-vitalite-noun lx-vitesse-noun lx-vivacite-noun
        lx-volonte-noun lx-volupte-noun lx-vraisemblance-noun lx-vulgarite-noun lx-vulnerabilite-noun lx-zele-noun
        lx-zizanie-noun mal-du-pays natalite orthodoxie precarite promptitude
        pugnacite qc-itinerance resilience satiete sens-de-l-humour sens-de-l-orientation
        subjectivite tp-anciennete volubilite
    """)

    /** « Le recyclage », « la pollution », as such. One time of it can take un or une. */
    private val ACTIONS = ids("""
        compostage deconfinement desegregation globalisation
        hameconnage irresolution lx-abattage-noun lx-abnegation-noun
        lx-abolition-noun lx-absolution-noun lx-absorption-noun lx-accostage-noun lx-acharnement-noun
        lx-acheminement-noun lx-achevement-noun lx-admiration-noun lx-adoration-noun lx-aeration-noun
        lx-affliction-noun lx-affolement-noun lx-agitation-noun lx-alienation-noun lx-alimentation-noun
        lx-alphabetisation-noun lx-ameublement-noun lx-aneantissement-noun lx-apaisement-noun lx-apanage-noun
        lx-approbation-noun lx-approvisionnement-noun lx-arbitrage-noun lx-archivage-noun lx-armement-noun
        lx-assainissement-noun lx-assentiment-noun lx-asservissement-noun lx-attention-noun lx-autodestruction-noun
        lx-avancement-noun lx-avenement-noun lx-aveuglement-noun lx-aviation-noun lx-babillage-noun lx-badinage-noun
        lx-battage-noun lx-bavardage-noun lx-blanchiment-noun lx-braconnage-noun lx-bravoure-noun lx-bronzage-noun
        lx-cassage-noun lx-castration-noun lx-censure-noun lx-cessation-noun lx-chauffage-noun lx-circulation-noun
        lx-climatisation-noun lx-clonage-noun lx-coagulation-noun lx-coercition-noun lx-cohesion-noun
        lx-colonisation-noun lx-combustion-noun lx-commercialisation-noun lx-communication-noun lx-compassion-noun
        lx-comprehension-noun lx-concentration-noun lx-conciliation-noun lx-concubinage-noun lx-confection-noun
        lx-confinement-noun lx-confiscation-noun lx-congelation-noun lx-conscription-noun lx-consentement-noun
        lx-conservation-noun lx-consternation-noun lx-contemplation-noun lx-contentement-noun lx-contention-noun
        lx-continuation-noun lx-contre-espionnage-noun lx-contrition-noun lx-cooperation-noun lx-coordination-noun
        lx-copulation-noun lx-corrosion-noun lx-corruption-noun lx-courtage-noun lx-covoiturage-noun
        lx-cremation-noun lx-crucifixion-noun lx-cryptage-noun lx-damnation-noun lx-dechargement-noun
        lx-declenchement-noun lx-decompression-noun lx-decontamination-noun lx-decouragement-noun
        lx-deforestation-noun lx-demantelement-noun lx-deminage-noun lx-demolition-noun lx-depistage-noun
        lx-deportation-noun lx-depravation-noun lx-derision-noun lx-deroulement-noun lx-desarmement-noun
        lx-desinfection-noun lx-desinvolture-noun lx-desolation-noun lx-detention-noun lx-determination-noun
        lx-devastation-noun lx-developpement-noun lx-devotion-noun lx-devouement-noun lx-diction-noun
        lx-diffamation-noun lx-discernement-noun lx-discretion-noun lx-discrimination-noun lx-dissimulation-noun
        lx-dissolution-noun lx-dissuasion-noun lx-divulgation-noun lx-domination-noun lx-dopage-noun
        lx-drainage-noun lx-dressage-noun lx-droiture-noun lx-ebullition-noun lx-education-noun lx-elaboration-noun
        lx-elevage-noun lx-elimination-noun lx-elocution-noun lx-eloignement-noun lx-emancipation-noun
        lx-embarquement-noun lx-embaumement-noun lx-emerveillement-noun lx-emigration-noun lx-encerclement-noun
        lx-endettement-noun lx-enervement-noun lx-enfermement-noun lx-enrolement-noun lx-enseignement-noun
        lx-entendement-noun lx-entetement-noun lx-epanouissement-noun lx-epuisement-noun lx-eradication-noun
        lx-erosion-noun lx-erudition-noun lx-espionnage-noun lx-etonnement-noun lx-etouffement-noun
        lx-evaporation-noun lx-eviction-noun lx-evitement-noun lx-exaltation-noun lx-excitation-noun
        lx-exclusion-noun lx-excommunication-noun lx-execution-noun lx-expansion-noun lx-expiation-noun
        lx-expiration-noun lx-exportation-noun lx-extermination-noun lx-extinction-noun lx-extorsion-noun
        lx-extraction-noun lx-extradition-noun lx-fabrication-noun lx-fascination-noun lx-fecondation-noun
        lx-fermentation-noun lx-fiction-noun lx-figuration-noun lx-fission-noun lx-flagellation-noun
        lx-fonctionnement-noun lx-fornication-noun lx-fraternisation-noun lx-freinage-noun lx-frequentation-noun
        lx-gardiennage-noun lx-gaspillage-noun lx-gestation-noun lx-gestion-noun lx-guidage-noun lx-habillement-noun
        lx-harcelement-noun lx-hibernation-noun lx-hydratation-noun lx-imagination-noun lx-immersion-noun
        lx-immigration-noun lx-importation-noun lx-inaction-noun lx-inattention-noun lx-incarceration-noun
        lx-incineration-noun lx-incomprehension-noun lx-incubation-noun lx-indecision-noun lx-indignation-noun
        lx-ingestion-noun lx-inhalation-noun lx-insemination-noun lx-insubordination-noun lx-intimidation-noun
        lx-introspection-noun lx-investiture-noun lx-ionisation-noun lx-irradiation-noun lx-irrigation-noun
        lx-isolation-noun lx-isolement-noun lx-legalisation-noun lx-levitation-noun lx-lobbying-noun
        lx-locomotion-noun lx-luxure-noun lx-management-noun lx-masturbation-noun lx-mecontentement-noun
        lx-meditation-noun lx-menage-noun lx-merchandising-noun lx-moderation-noun lx-modernisation-noun
        lx-mondialisation-noun lx-naturalisation-noun lx-navigation-noun lx-nettoyage-noun lx-neutralisation-noun
        lx-numerotation-noun lx-nutrition-noun lx-obstination-noun lx-obtention-noun lx-oppression-noun
        lx-oxydation-noun lx-oxygenation-noun lx-parrainage-noun lx-participation-noun lx-parution-noun
        lx-pendaison-noun lx-perdition-noun lx-peremption-noun lx-perfection-noun lx-persecution-noun
        lx-persuasion-noun lx-pillage-noun lx-pilotage-noun lx-piratage-noun lx-planification-noun lx-pollution-noun
        lx-pourriture-noun lx-precipitation-noun lx-premeditation-noun lx-preservation-noun lx-prevention-noun
        lx-privatisation-noun lx-probation-noun lx-procreation-noun lx-prohibition-noun lx-proliferation-noun
        lx-propagation-noun lx-propulsion-noun lx-protection-noun lx-purification-noun lx-putrefaction-noun
        lx-racolage-noun lx-ramassage-noun lx-rationalisation-noun lx-rationnement-noun lx-ravitaillement-noun
        lx-rayonnement-noun lx-reclusion-noun lx-recouvrement-noun lx-recrutement-noun lx-recueillement-noun
        lx-recuperation-noun lx-redemption-noun lx-reeducation-noun lx-refraction-noun lx-refrigeration-noun
        lx-regeneration-noun lx-regulation-noun lx-rehabilitation-noun lx-reincarnation-noun lx-reinsertion-noun
        lx-reintegration-noun lx-relaxation-noun lx-remorquage-noun lx-repassage-noun lx-repression-noun
        lx-reproduction-noun lx-resignation-noun lx-resurrection-noun lx-retablissement-noun lx-reunification-noun
        lx-saccage-noun lx-saturation-noun lx-secession-noun lx-sechage-noun lx-seduction-noun lx-segregation-noun
        lx-sensibilisation-noun lx-sequencage-noun lx-sevrage-noun lx-signalisation-noun lx-socialisation-noun
        lx-sophistication-noun lx-soumission-noun lx-sous-titrage-noun lx-stabilisation-noun lx-sterilisation-noun
        lx-stockage-noun lx-stupefaction-noun lx-subversion-noun lx-suffocation-noun lx-suffrage-noun
        lx-supervision-noun lx-surpopulation-noun lx-synchronisation-noun lx-tapage-noun lx-teleportation-noun
        lx-timing-noun lx-tissage-noun lx-titularisation-noun lx-transmission-noun lx-triage-noun
        lx-unification-noun lx-usure-noun lx-utilisation-noun lx-vagabondage-noun lx-validation-noun
        lx-veneration-noun lx-ventilation-noun lx-verrouillage-noun lx-vieillissement-noun lx-visualisation-noun
        lx-voisinage-noun lx-zonage-noun phishing qc-achalandage segmentation tp-cohabitation tp-desinformation
        tp-hebergement tp-integration tp-recyclage tutoiement vouvoiement
    """)

    /** « Le contraire », « la vaisselle », « l'argot ». */
    private val OTHERS = ids("""
        discorde fr-garde-alternee fr-petite-souris fr-tri-selectif intelligence-artificielle lx-affut-noun
        lx-antimatiere-noun lx-apocalypse-noun lx-argot-noun lx-arrache-noun lx-autodefense-noun lx-avant-garde-noun
        lx-bac-noun lx-baille-noun lx-bien-fonde-noun lx-catharsis-noun lx-celibat-noun lx-change-noun lx-chaud-noun
        lx-concorde-noun lx-contagion-noun lx-contraire-noun lx-cuisson-noun lx-debauche-noun lx-declin-noun
        lx-deni-noun lx-depose-noun lx-detente-noun lx-discipline-noun lx-donne-noun lx-drague-noun lx-ecoute-noun
        lx-entraide-noun lx-epargne-noun lx-essor-noun lx-euthanasie-noun lx-eveil-noun lx-exil-noun lx-faite-noun
        lx-fonte-noun lx-foulee-noun lx-franc-jeu-noun lx-frime-noun lx-fumette-noun lx-genese-noun lx-giron-noun
        lx-gouverne-noun lx-gros-noun lx-hate-noun lx-house-noun lx-imparfait-noun lx-incognito-noun
        lx-indicatif-noun lx-intox-noun lx-inverse-noun lx-kabuki-noun lx-karma-noun lx-laisser-aller-noun lx-large-noun
        lx-leadership-noun lx-loose-noun lx-maintien-noun lx-malbouffe-noun lx-manger-noun lx-martyre-noun
        lx-mieux-noun lx-mitard-noun lx-moi-noun lx-monte-noun lx-necessaire-noun lx-non-respect-noun
        lx-opprobre-noun lx-ordinaire-noun lx-plonge-noun lx-positif-noun lx-pret-a-porter-noun lx-principal-noun
        lx-quotidien-noun lx-ras-le-bol-noun lx-recel-noun lx-recherche-noun lx-recup-noun lx-renommee-noun
        lx-restant-noun lx-reste-noun lx-revente-noun lx-ridicule-noun lx-rigolade-noun lx-risee-noun lx-roussi-noun
        lx-sellette-noun lx-sex-appeal-noun lx-sort-noun lx-sous-effectif-noun lx-steno-noun lx-succion-noun lx-superbe-noun
        lx-tombee-noun lx-trafic-noun lx-train-train-noun lx-transit-noun lx-trefonds-noun lx-trepas-noun
        lx-triche-noun lx-troc-noun lx-turbin-noun lx-unisson-noun lx-vaisselle-noun lx-vape-noun lx-vecu-noun
        lx-venue-noun lx-vogue-noun marche-arriere maternelle
        mode-avion pension-complete qc-fee-des-dents qc-garde-partagee
        qu-en-dira-t-on restauration-rapide service-apres-vente terminale toilette-soins tp-interim tp-plat-du-jour tutelle
    """)

    /** Food, drinks, and materials, shown with du, de la, or de l'. */
    val WITH_DU: Set<String> = FOOD_AND_DRINKS + MATERIALS

    /**
     * Ideas, qualities, illnesses, sports, subjects, and things there is one of, shown with le, la, or
     * l'. For some, un or une names another thing on the card: « un présent » is a gift, « une presse »
     * a machine, and « une toilette » an outfit.
     */
    val WITH_LE: Set<String> = SPORTS_AND_GAMES + SUBJECTS + HEALTH + NATURE_AND_TIME +
        SOCIETY + FEELINGS_AND_QUALITIES + ACTIONS + OTHERS

    private fun ids(text: String): Set<String> = text.split(' ', '\n').filterTo(HashSet()) { it.isNotEmpty() }
}
