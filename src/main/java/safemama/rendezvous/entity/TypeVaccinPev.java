package safemama.rendezvous.entity;

public enum TypeVaccinPev {
    // Naissance (PEV : Programme Elargie de Vaccination)
    VPO_0("VPO 0", 0, false),
    BCG("BCG", 0, true),

    // 2 mois (PEV)
    DTC_HEPB_HIB_1("DTC-HepB-Hib 1", 8, true),
    VPO_1("VPO 1", 8, false),
    PNEUMO_1("Pneumo 1", 8, false),
    ROTA_1("Rota 1", 8, false),

    // 3 mois (PEV)
    DTC_HEPB_HIB_2("DTC-HepB-Hib 2", 12, true),
    VPO_2("VPO 2", 12, false),
    PNEUMO_2("Pneumo 2", 12, false),
    ROTA_2("Rota 2", 12, false),

    // 4 mois (PEV)
    DTC_HEPB_HIB_3("DTC-HepB-Hib 3", 16, true),
    VPO_3("VPO 3", 16, false),
    PNEUMO_3("Pneumo 3", 16, false),
    ROTA_3("Rota 3", 16, false),
    VPI("VPI", 16, false),

    // 9 mois & 15-18 mois (PEV)
    RR_1("RR1", 36, true),
    VAA("VAA", 36, true),
    RR_2("RR2", 60, true),

    // Grossesse (VAT)
    VAT_1("VAT 1", 0, false),
    VAT_2("VAT 2", 4, false),
    VAT_3("VAT 3", 28, false),
    VAT_4("VAT 4", 80, false),
    VAT_5("VAT 5", 132, false);

    private final String libelle;
    private final int ageCibleSemaines;
    private final boolean flaconMultiDose;

    TypeVaccinPev(String libelle, int ageCibleSemaines, boolean flaconMultiDose) {
        this.libelle = libelle;
        this.ageCibleSemaines = ageCibleSemaines;
        this.flaconMultiDose = flaconMultiDose;
    }

    public String getLibelle() {
        return libelle;
    }

    public int getAgeCibleSemaines() {
        return ageCibleSemaines;
    }

    public boolean isFlaconMultiDose() {
        return flaconMultiDose;
    }

    public static boolean estFlaconMultiDose(String codeOuLibelle) {
        if (codeOuLibelle == null || codeOuLibelle.isBlank()) {
            return false;
        }
        String normalise = codeOuLibelle.trim().replace("-", "_").replace(" ", "_");
        for (TypeVaccinPev v : values()) {
            if (v.name().equalsIgnoreCase(normalise) || v.libelle.equalsIgnoreCase(codeOuLibelle.trim())) {
                return v.flaconMultiDose;
            }
        }
        return false;
    }
}
