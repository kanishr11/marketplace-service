package com.marketplace.seller.mapper;

import com.marketplace.seller.dto.SellerApplicationResponse;
import com.marketplace.seller.dto.SellerDocumentResponse;
import com.marketplace.seller.dto.SellerStatusHistoryResponse;
import com.marketplace.seller.entity.SellerDocument;
import com.marketplace.seller.entity.SellerProfile;
import com.marketplace.seller.entity.SellerStatusHistory;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SellerMapper {

	SellerDocumentResponse toDocumentResponse(SellerDocument document);

	@Mapping(target = "changedBy", source = "changedBy.id")
	SellerStatusHistoryResponse toHistoryResponse(SellerStatusHistory history);

	@Mapping(target = "userId", source = "profile.user.id")
	@Mapping(target = "documents", source = "documents")
	@Mapping(target = "statusHistory", source = "statusHistory")
	SellerApplicationResponse toApplicationResponse(
			SellerProfile profile,
			List<SellerDocument> documents,
			List<SellerStatusHistory> statusHistory
	);
}
