package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import unbbayes.io.BaseIO;
import unbbayes.io.mebn.prowl2.owlapi.INonPROWLClassExtractor;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIOntologyUser;
import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;

/**
 * This is a common interface for I/O classes that loads or stores an SSBN (or a
 * classic Bayes net generated from scratch) in PR-OWL 2 format, with the PR-OWL
 * 2 SSBN schema (<a href=
 * "https://pr-owl.org/pr-owl-ssbn.owl">https://pr-owl.org/pr-owl-ssbn.owl</a>).
 * 
 * @author cardialfly
 *
 */
public interface IPROWL2SSBNIO extends BaseIO, IPROWL2ModelUser, IOWLAPIOntologyUser, INonPROWLClassExtractor {

}
