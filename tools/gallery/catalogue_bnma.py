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
off, or the model out, we do it at once. We don't repair an author's numbers.

``sha256`` pins the file as it was downloaded on ``RETRIEVED``. If the repository changes a file, the import stops.
``authors`` are written as on the page.
"""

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
        "Environmental Management, 76(7)",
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
        "19(7):e0307866",
        "doi": "10.59381/icynivzdkw",
        "sha256": "5b7fd8556140abf1cc44896352d33ce9c24871f6322ab8303e0cb8f7f57c66da",
        "nodes": 17,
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


def page(model_id):
    """The model's page in the repository, for the gallery's "Source" link."""
    return "https://%s/bn/%d" % (BNMA_HOST, (MODELS.get(model_id) or LINKED[model_id])["bnma"])


def url(model_id):
    """The address of the original Netica file. Only a model that the gallery may copy has one here."""
    return "https://%s/bnrepo/?slice=download&format=dne&bnId=%d" % (BNMA_HOST, MODELS[model_id]["bnma"])


def licence_text():
    """The licence in one sentence, as the Uber TL ruled: with its version and how we know it."""
    return "%s, version %s: %s" % (LICENCE["name"], LICENCE["version"], LICENCE["url"])
