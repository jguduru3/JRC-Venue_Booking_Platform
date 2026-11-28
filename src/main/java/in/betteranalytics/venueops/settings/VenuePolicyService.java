package in.betteranalytics.venueops.settings;

import in.betteranalytics.venueops.audit.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The current venue's commercial rules: stored rules, or the product defaults when the venue never changed them. */
@Service
public class VenuePolicyService {
    private final VenuePolicyRepository repo;
    private final AuditService audit;

    public VenuePolicyService(VenuePolicyRepository repo, AuditService audit) {
        this.repo = repo;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public VenuePolicy current() {
        return repo.findFirstBy().map(VenuePolicyRecord::getRules).orElseGet(VenuePolicy::defaults);
    }

    @Transactional
    public VenuePolicy update(VenuePolicy rules) {
        VenuePolicyRecord rec = repo.findFirstBy().orElse(null);
        VenuePolicy before = rec == null ? VenuePolicy.defaults() : rec.getRules();
        if (rec == null) {
            rec = repo.save(new VenuePolicyRecord(rules));
        } else {
            rec.setRules(rules);
        }
        audit.record("POLICY_CHANGED", "VenuePolicy", rec.getId(), before + " -> " + rules);
        return rules;
    }
}
