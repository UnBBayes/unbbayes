# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The published models from the BNMA repository that the gallery uses (issue #4141).

The Bayesian Network Modelling Association (BNMA) keeps a repository to which people upload their models and choose
a licence for them: https://bnma.co/bnrepo/. Rommel saw the list of the first Netica files and said yes to the 16
models in ``MODELS`` (28 December 2026); ``LINKED`` has the five that get a link only. The rules are the Uber TL's
rulings on #4141.

**The licence** is written as we know it: the pages say "CC-BY" and name no version. The site's upload form links the
text of version 3.0. So every entry says "version 3.0 according to the upload form", never 4.0.

**A copy** is taken only if we know who made the *model*, and the file's own statement comes first. If the file names
the makers, the page has to name all of them; the paper may have more authors, who measured, planned or wrote. If the
file names nobody, the page has to name all authors of the model's paper. Otherwise the model is only linked, also if
something suggests that somebody else uploaded it. If an author, or whoever holds the rights, asks us to take a name
off, or the model out, we take it off our pages and stop its download at once. We don't repair an author's numbers.

``sha256`` pins the file as it was downloaded on ``RETRIEVED``. If the repository changes a file, the import stops.
``authors`` are written as on the page. ``doi`` is the DOI of the *model*, which the page calls "BN DOI"; ``citation``
is the paper, book or data that the page cites, with the paper's own DOI in it (from Crossref, 28 December 2026).
``cite()`` puts the two together, the model first.
"""

import json
import os

BNMA_HOST = "bnma.co"
REPOSITORY = "Bayesian Network Modelling Association (BNMA), BN repository"
REPOSITORY_URL = "https://bnma.co/bnrepo/"

#: The day the files were downloaded, and the day each model's page and the upload form were read.
RETRIEVED = "2026-12-26"
PAGES_READ = "2026-12-28"

LICENCE = {
    "name": "CC BY",
    "version": "3.0 according to the upload form of the site, read on %s; the model's page names no version" % PAGES_READ,
    "url": "https://creativecommons.org/licenses/by/3.0/",
}

#: Said with every copy, after what we changed. The licence asks for both: no warranty, no endorsement.
NO_WARRANTY = "The authors and UnBBayes give no warranty for this model."
NO_ENDORSEMENT = "The authors have not checked this copy and do not endorse UnBBayes."

#: The models of which the gallery has a converted copy. ``bnma`` is the number in the model's address;
#: ``copyright`` would be the author's copyright line, and no page or file has one.
MODELS = {
    # Why a copy: the file names its three modelers, the same as the page. The paper has nine authors.
    # (The names stand in the original's title box, "Modelers", which the import leaves out.)
    "brown-trout": {
        "bnma": 2892,
        "title": "BrownTroutBDN_v250804",
        "authors": "C.J. Kotalik, F.E. Rowland, B.G. Marcot",
        "citation": "Kotalik, C.J., Rowland, F.E., Marcot, B.G., Skrabis, K., Walters, D.M., Hinck, J.E., Clements, W., "
        "Richer, E. & Isanhart, J. (2026). Causal networks to inform decisions for ecological restoration. "
        "Environmental Management, 76(1), 7. doi:10.1007/s00267-025-02323-x. Correction: doi:10.1007/s00267-026-02411-6",
        "doi": "10.59381/aueoizszbj",
        "sha256": "6b6fbf26f9e9dbde4af0b6e63a071498b90f4bb3ecefa0a4c88814f03ca95e7c",
        "nodes": 9,
        "note": "It has two decisions but no values for them, so UnBBayes can't recommend one.",
    },
    "cancer": {
        "bnma": 99,
        "title": "Cancer",
        "authors": "K.B. Korb and A.E. Nicholson",
        "citation": "Korb, K.B. & Nicholson, A.E. (2010). Bayesian Artificial Intelligence. CRC Press, Inc.",
        "doi": None,
        "sha256": "631c900a7e2e0a8f146aee067e5e17450b3235845cb618e0a96f0b33a3474a3c",
        "nodes": 5,
    },
    "car-net-camml": {
        "bnma": 89,
        "title": "car-net-camml",
        "authors": "Kevin Korb",
        "citation": "Learned by CaMML from the auto-mpg data: Bache, K. & Lichman, M. (2013). UCI Machine Learning "
        "Repository. Irvine, CA: University of California, School of Information and Computer Science",
        "doi": None,
        "sha256": "73d68374d919e75409040b3d0235527aa3352e525f53328a0c73dd5d1ec63ec7",
        "nodes": 8,
    },
    "go-surfing": {
        "bnma": 113,
        "title": "Go Surfing?",
        "authors": "Bayesian Intelligence",
        "citation": None,
        "doi": None,
        "sha256": "d34404a1773c6993bc1fc0a8f22728c421211596b4a165a6f86af264dd1de61f",
        "nodes": 9,
    },
    "iris": {
        "bnma": 190,
        "title": "iris",
        "authors": "M. Fraser",
        "citation": "Learned from the data of Fisher, R.A. (1936). The use of multiple measurements in taxonomic problems. "
        "Annals of human genetics, 7(2):179-188",
        "doi": None,
        "sha256": "1e7a99074424aaf053cbf086350fe4c241a12592910241a4853fa3834ee40273",
        "nodes": 5,
    },
    "koalas": {
        "bnma": 126,
        "title": "Koalas",
        "authors": "Dhananjay Thiruvady",
        "citation": None,
        "doi": None,
        "sha256": "450c50cfdad1bc2bfc2c95d178ef4b6364247cf05a9ad537dd0e3370bfe7baee",
        "nodes": 10,
        "note": "The model's page says that the example is fictitious.",
    },
    "lady-tasting-tea": {
        "bnma": 2888,
        "title": "The Lady Tasting Tea_extension",
        "authors": "John Xie",
        "citation": "Xie, G. (2024). A Bayesian network for modelling the Lady tasting tea experiment. PLoS ONE, "
        "19(7):e0307866. doi:10.1371/journal.pone.0307866",
        "doi": "10.59381/icynivzdkw",
        "sha256": "5b7fd8556140abf1cc44896352d33ce9c24871f6322ab8303e0cb8f7f57c66da",
        "nodes": 17,
        # the paper says Gang Xie, the page John Xie; the ORCID record that the paper gives has both
        "names": "The author publishes as Gang Xie and as John Xie.",
        "names_source": "https://orcid.org/0000-0002-3173-7609",
    },
    "monty-hall": {
        "bnma": 124,
        "title": "Monty Hall Decision Problem",
        "authors": "Owen Woodberry",
        "citation": None,
        "doi": None,
        "sha256": "6bbb5ce1e86e0428f8d7f1971e439c1406b3e84794b2145983ab7412d7aeb7d8",
        "nodes": 6,
    },
    "motion": {
        "bnma": 110,
        "title": "Motion",
        "authors": "Bayesian Intelligence",
        "citation": None,
        "doi": None,
        "sha256": "6a2524b6c737e1e3649eaa4b53905651987b7c192422b6d546a326c1f2a8c8a1",
        "nodes": 4,
    },
    "native-fish": {
        "bnma": 107,
        "title": "Native Fish V1",
        "authors": "Bayesian Intelligence",
        "citation": None,
        "doi": None,
        "sha256": "32751018d9d3d7f0f5f6872ce20b423ac254b9c90670928aa8ce9fcaa6143e39",
        "nodes": 7,
    },
    "phytophthora": {
        "bnma": 208,
        "title": "Phytophthora_invasiveness_FINAL",
        "authors": "Bruce G. Marcot, Peter Scott, Treena Burgess",
        "citation": None,
        "doi": None,
        "sha256": "aa7c759c169fe03b71454ab6a224ac2f9db7352d591b9b0f36e10de9bda7c36a",
        "nodes": 25,
    },
    "popperian-language": {
        "bnma": 111,
        "title": "Popperian Language Patterns",
        "authors": "Bayesian Intelligence",
        "citation": None,
        "doi": None,
        "sha256": "ce4fb16ff8cc1fb85a3c12c9686061882a5e289543b25c7b77ddcb4e967a29ae",
        "nodes": 12,
    },
    "rail-maintenance": {
        "bnma": 130,
        "title": "Rail Maintenance Modelling",
        "authors": "Dhananjay Thiruvady",
        "citation": None,
        "doi": None,
        "sha256": "b0ad814efd6a7207f969edeb3e137f35776ad3ad758bdb3467b5485b5bd7a4da",
        "nodes": 11,
    },
    "revolver": {
        "bnma": 125,
        "title": "Revolver",
        "authors": "Dhananjay Thiruvady",
        "citation": None,
        "doi": None,
        "sha256": "2dd3a68163bc225cfc74bf96e00d122b34ea3f1546874ed392c76847e94eb0a7",
        "nodes": 4,
    },
    "steroid-use": {
        "bnma": 112,
        "title": "Steroid Use Check",
        "authors": "Bayesian Intelligence",
        "citation": None,
        "doi": None,
        "sha256": "ceb1f53c19755ed0988cc35bf9354e592867e51ea7393cb46c5bd8940a272ccc",
        "nodes": 2,
    },
    "waterhole-fence": {
        "bnma": 114,
        "title": "Waterhole Fence",
        "authors": "Bayesian Intelligence",
        "citation": None,
        "doi": None,
        "sha256": "53b7acf688bf29667a637c7b03d3fa05423895742d7b26cbb96a564aee2b5a68",
        "nodes": 10,
    },
}

#: Models that the gallery only links, and why. Nothing of them is in this repository.
LINKED = {
    "song-sparrow": {
        "bnma": 2893,
        "title": "SongSparrowBDN_v250804",
        "authors": "C.J. Kotalik, F.E. Rowland, B.G. Marcot",
        "why": "Its costs are positive numbers, which UnBBayes counts as gains, so it would recommend the most "
        "expensive choice. We don't repair an author's numbers.",
    },
    "amniocentesis": {
        "bnma": 108,
        "title": "Amniocentesis Test",
        "authors": "Dan Rogers",
        "why": "We aren't sure that we may copy it, so we link it.",
    },
    "marten-age": {
        "bnma": 230,
        "title": "Predicting Age of Martens From Capture Data",
        "authors": "Bruce G. Marcot",
        "why": "We aren't sure that we may copy it, so we link it.",
    },
    "film-risk": {
        "bnma": 2889,
        "title": "35mm B&W Film risk rating 240319 EM",
        "authors": "Bruce G. Marcot",
        "why": "We aren't sure that we may copy it, so we link it.",
    },
    "ruth-3d": {
        "bnma": 2891,
        "title": "Ruth_3D",
        "authors": "John Xie",
        "why": "We aren't sure that we may copy it, so we link it.",
    },
}


#: What the gallery shows, as the Product designer ruled on #4141 (28 December 2026): a name that people can read
#: (the authors' title stays in the credit and the notice), and one line of at most 90 characters on what the model
#: is about, with its field.
SHOWN = {
    "brown-trout": ("Brown trout",
                    "Ecology: does restoring a stream bring the trout back?",
                    "Ecologia: recuperar um riacho traz as trutas de volta?"),
    "cancer": ("Cancer",
               "Medicine, teaching: a first example with two causes and two signs of cancer",
               "Medicina, ensino: um primeiro exemplo com duas causas e dois sinais de câncer"),
    "car-net-camml": ("Cars (learned from data)",
                      "Industry: how weight, power and origin of a car go with its fuel use",
                      "Indústria: como peso, potência e origem de um carro se ligam ao consumo"),
    "go-surfing": ("Go Surfing?",
                   "Teaching: a decision with uncertain forecasts of wind and swell",
                   "Ensino: uma decisão com previsões incertas de vento e ondulação"),
    "iris": ("Iris flowers (learned from data)",
             "Biology, teaching: tells three kinds of iris apart by their petals and sepals",
             "Biologia, ensino: distingue três espécies de íris pelas pétalas e sépalas"),
    "koalas": ("Koalas",
               "Ecology: two decisions about too many koalas on an island",
               "Ecologia: duas decisões sobre o excesso de coalas em uma ilha"),
    "lady-tasting-tea": ("Lady tasting tea",
                         "Teaching: Fisher's experiment with eight cups of tea",
                         "Ensino: o experimento de Fisher com oito xícaras de chá"),
    "monty-hall": ("Monty Hall Decision Problem",
                   "Games: stay with your door, or swap?",
                   "Jogos: ficar com a sua porta ou trocar?"),
    "motion": ("Motion",
               "Physics, teaching: a position from start, speed and time",
               "Física, ensino: uma posição a partir de início, velocidade e tempo"),
    "native-fish": ("Native fish",
                    "Ecology: how drought and pesticide affect the native fish of a river",
                    "Ecologia: como a seca e o pesticida afetam os peixes nativos de um rio"),
    "phytophthora": ("Phytophthora invasiveness",
                     "Ecology: how invasive a plant pathogen is, from its traits",
                     "Ecologia: quão invasor é um patógeno de plantas, pelas suas características"),
    "popperian-language": ("Popperian Language Patterns",
                           "Teaching: three causal chains, an example of causal discovery",
                           "Ensino: três cadeias causais, um exemplo de descoberta causal"),
    "rail-maintenance": ("Rail Maintenance Modelling",
                         "Industry: will a railway track fail, given weather, traffic and maintenance?",
                         "Indústria: um trilho vai falhar, dados o clima, o tráfego e a manutenção?"),
    "revolver": ("Revolver",
                 "Games: a puzzle about two bullets in neighbouring chambers",
                 "Jogos: um quebra-cabeça com duas balas em câmaras vizinhas"),
    "steroid-use": ("Steroid Use Check",
                    "Medicine, teaching: a test that can be wrong, in two nodes",
                    "Medicina, ensino: um teste que pode errar, em dois nós"),
    "waterhole-fence": ("Waterhole Fence",
                        "Ecology: is a fence around a waterhole worth it for the plants?",
                        "Ecologia: vale a pena cercar um bebedouro para proteger as plantas?"),
    "song-sparrow": ("Song sparrow",
                     "Ecology: which restoration of a habitat helps the song sparrow?",
                     "Ecologia: que recuperação do habitat ajuda o pardal-cantor?"),
    "amniocentesis": ("Amniocentesis Test",
                      "Medicine: a decision about a test before birth",
                      "Medicina: uma decisão sobre um exame pré-natal"),
    "marten-age": ("Predicting Age of Martens From Capture Data",
                   "Ecology: the age of a marten, from what is measured when it is caught",
                   "Ecologia: a idade de uma marta, pelo que se mede na captura"),
    "film-risk": ("Risk to black-and-white film",
                  "Industry: the risk to old black-and-white film",
                  "Indústria: o risco para filmes antigos em preto e branco"),
    "ruth-3d": ("Female rib cage",
                "Medicine: the size and shape of the female rib cage",
                "Medicina: o tamanho e a forma da caixa torácica feminina"),
}

#: Shown with a model, in English and Portuguese.
NOTES = {
    "brown-trout": ("It has two decisions but no values for them, so UnBBayes can't recommend one.",
                    "Tem duas decisões, mas nenhum valor para elas, então o UnBBayes não pode recomendar uma."),
    "koalas": ("The authors say that the example is made up.", "Os autores dizem que o exemplo é inventado."),
    "song-sparrow": ("UnBBayes counts its costs as gains, so it would recommend the most expensive choice.",
                     "O UnBBayes conta os custos dele como ganhos, por isso recomendaria a opção mais cara."),
}


def entries(root):
    """The entries of examples/gallery/bnma/gallery.yaml by id. Its values are all JSON (import_bnlearn.to_yaml)."""
    with open(os.path.join(str(root), "examples", "gallery", "bnma", "gallery.yaml"), encoding="utf-8") as f:
        lines = f.read().split("models:\n", 1)[1].splitlines()
    out, block = [], None
    for line in lines:
        indent = len(line) - len(line.lstrip(" -"))
        key, value = line.lstrip(" -").split(":", 1)
        if line.startswith("  - "):
            out.append({})
        if indent == 4 and not value:
            block = out[-1][key] = {}
        else:
            (out[-1] if indent == 4 else block)[key] = json.loads(value)
    return {e["id"]: e for e in out}


def page(model_id):
    """The model's page in the repository, for the gallery's "Source" link."""
    return "https://%s/bn/%d" % (BNMA_HOST, (MODELS.get(model_id) or LINKED[model_id])["bnma"])


def cite(model_id):
    """How to cite a model: its makers, title and page, with the model's DOI, and then the paper, book or data."""
    m = MODELS[model_id]
    text = "%s. %s. BNMA, %s" % (m["authors"], m["title"], page(model_id))
    if m["doi"]:
        text += ", doi:" + m["doi"]
    return text + (". " + m["citation"] if m["citation"] else "")


def url(model_id):
    """The address of the original Netica file. Only a model that the gallery may copy has one here."""
    return "https://%s/bnrepo/?slice=download&format=dne&bnId=%d" % (BNMA_HOST, MODELS[model_id]["bnma"])


def licence_text():
    """The licence in one sentence, as the Uber TL ruled: with its version and how we know it."""
    return "%s, version %s: %s" % (LICENCE["name"], LICENCE["version"], LICENCE["url"])
