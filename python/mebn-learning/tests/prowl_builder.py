"""A builder of small PR-OWL 1 files (flat RDF/XML) for the tests of ``mebn_learning.coverage``.

Only what the coverage reads: MFrags, ordinary variables with their entity types, resident and input
nodes with arguments, values, parents and local distributions, and context nodes.
"""

from __future__ import annotations

from xml.sax.saxutils import escape


class Builder:
    def __init__(self) -> None:
        self.parts: list[str] = []
        self.ovs: dict[tuple[str, str], str] = {}
        self.entities: set[str] = set()
        self._n = 0
        self.mfrags: set[str] = set()
        self.res_args: dict[str, list[str]] = {}
        self.res_mfrag: dict[str, str] = {}

    def _id(self, prefix: str) -> str:
        self._n += 1
        return f"{prefix}{self._n}"

    def ov(self, mfrag: str, name: str, entity: str) -> None:
        self.mfrags.add(mfrag)
        self.entities.add(entity)
        self.ovs[(mfrag, name)] = entity

    def _args(self, owner: str, mfrag: str, names: list[str]) -> str:
        for i, n in enumerate(names, 1):
            self.parts.append(
                f'<SimpleArgRelationship rdf:ID="{owner}_{i}"><hasArgNumber>{i}</hasArgNumber>'
                f'<isArgumentOf rdf:resource="#{owner}"/><hasArgTerm rdf:resource="#{mfrag}.{n}"/></SimpleArgRelationship>'
            )
        return ""

    def res(
        self, name: str, mfrag: str, args: list[str], values: str, parents: list[str] | None = None, decl: str = ""
    ) -> None:
        """values: "cat" (two states), "bool", or "entity:<Type>"."""
        self.mfrags.add(mfrag)
        self.res_args[name] = args
        self.res_mfrag[name] = mfrag
        ps = "".join(f'<hasParent rdf:resource="#{p}"/>' for p in (parents or []))
        if values == "bool":
            vals = "".join(
                f'<hasPossibleValues><BooleanRVState rdf:ID="{name}_{v}"/></hasPossibleValues>' for v in "TF"
            )
        elif values == "cat":
            vals = "".join(
                f'<hasPossibleValues><CategoricalRVState rdf:ID="{name}_{v}"/></hasPossibleValues>'
                for v in ("lo", "hi")
            )
        else:
            ent = values.split(":", 1)[1]
            self.entities.add(ent)
            vals = f'<hasPossibleValues rdf:resource="#{ent}_label"/>'
        pd = (
            f'<hasProbDist><ProbDist rdf:ID="{name}_pd"><hasDeclaration>{escape(decl)}</hasDeclaration></ProbDist></hasProbDist>'
            if decl
            else ""
        )
        self.parts.append(
            f'<Domain_Res rdf:ID="{name}"><isResidentNodeIn rdf:resource="#{mfrag}"/>'
            f"{self._args(name, mfrag, args)}{vals}{ps}{pd}</Domain_Res>"
        )

    def inp(self, name: str, of: str, mfrag: str, args: list[str]) -> str:
        """An input node that instantiates resident node ``of`` with the ordinary variables ``args``."""
        self.parts.append(
            f'<Generative_input rdf:ID="{name}"><isInputInstanceOf rdf:resource="#{of}"/>'
            f'<isInputNodeIn rdf:resource="#{mfrag}"/>{self._args(name, mfrag, args)}</Generative_input>'
        )
        return name

    def ctx(self, mfrag: str, formula: tuple) -> None:
        """A context node; ``formula`` is (head, arg, ...) with an arg an ordinary-variable name or a formula."""
        self._formula(mfrag, formula, top=True)

    def _formula(self, mfrag: str, f: tuple, top: bool) -> str:
        cid = self._id("CX")
        head, *args = f
        for i, a in enumerate(args, 1):
            term = self._formula(mfrag, a, top=False) if isinstance(a, tuple) else f"{mfrag}.{a}"
            self.parts.append(
                f'<SimpleArgRelationship rdf:ID="{cid}_{i}"><hasArgNumber>{i}</hasArgNumber>'
                f'<isArgumentOf rdf:resource="#{cid}"/><hasArgTerm rdf:resource="#{term}"/></SimpleArgRelationship>'
            )
        where = f'<isContextNodeIn rdf:resource="#{mfrag}"/>' if top else ""
        self.parts.append(f'<Context rdf:ID="{cid}">{where}<isContextInstanceOf rdf:resource="#{head}"/></Context>')
        return cid

    def build(self) -> str:
        decl = []
        for m in sorted(self.mfrags):
            decl.append(f'<Domain_MFrag rdf:ID="{m}"/>')
        for e in sorted(self.entities):
            decl.append(f'<MetaEntity rdf:ID="{e}_label"/>')
        for (m, n), e in sorted(self.ovs.items()):
            decl.append(
                f'<OVariable rdf:ID="{m}.{n}"><isSubsBy rdf:resource="#{e}_label"/><isOVariableIn rdf:resource="#{m}"/></OVariable>'
            )
        for b in ("equalto", "not", "and"):
            decl.append(f'<BuiltInRV rdf:ID="{b}"/>')
        return (
            '<?xml version="1.0"?><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">'
            + "".join(decl)
            + "".join(self.parts)
            + "</rdf:RDF>"
        )
