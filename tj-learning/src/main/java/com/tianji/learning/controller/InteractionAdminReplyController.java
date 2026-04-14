package com.tianji.learning.controller;

import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.query.ReplyPageQuery;
import com.tianji.learning.domain.vo.ReplyVO;
import com.tianji.learning.service.IInteractionReplyService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/replies")
@Api(tags = "管理端互动问题的回答或评论")
@RequiredArgsConstructor
public class InteractionAdminReplyController {
    private final IInteractionReplyService interactionReplyService;
    @GetMapping("/page")
    @ApiOperation("管理端分页查询回答或评论")
    public PageDTO<ReplyVO> getReplyPage(ReplyPageQuery query){
        return interactionReplyService.getReplyPage(query,true);
    }
    @PutMapping("/{id}/hidden/{hidden}")
    @ApiOperation("修改回答或评论的隐藏状态")
    public void updateHidden(@PathVariable Long id,@PathVariable Boolean hidden){
        interactionReplyService.updateHidden(id,hidden);
    }
}
