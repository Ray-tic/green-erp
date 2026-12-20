package com.greenerp.procurement.evaluation;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// Pondérations des critères (un poids à 0 désactive le critère) et facteurs de confiance appliqués à la qualité
// des données environnementales : une donnée déclarée vaut moins qu'une donnée vérifiée.
@ConfigurationProperties(prefix = "procurement.evaluation")
public record EvaluationProperties(
        @DefaultValue("0.4") double punctualityWeight,
        @DefaultValue("0.4") double qualityWeight,
        @DefaultValue("0.2") double environmentWeight,
        @DefaultValue("1.0") double verifiedFactor,
        @DefaultValue("0.6") double estimatedFactor,
        @DefaultValue("0.3") double declaredFactor) {
}
